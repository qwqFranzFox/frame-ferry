package dev.a6300.companion.data;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Size;

import dev.a6300.companion.core.PtCodec;
import dev.a6300.companion.core.ShotFormat;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The gallery seam. Everything MediaStore-shaped lives here: where files go,
 * how they are published, how to read them back, how to get a thumbnail.
 *
 * The interface is four small things -- save / recent / thumbnail / openIntent --
 * and the callers never see IS_PENDING, RELATIVE_PATH or a MIME type.
 */
public final class ShotStore {

    public static final String ALBUM = "Pictures/A6300";
    private static final String ALBUM_PREFIX = ALBUM + "/";

    private final ContentResolver resolver;

    public ShotStore(Context context) {
        this.resolver = context.getApplicationContext().getContentResolver();
    }

    /**
     * Publish one downloaded object. The pending row is always either published
     * or deleted; a failed write never leaves an invisible file behind.
     */
    public Shot save(byte[] bytes, long takenAtMs) throws IOException {
        if (bytes == null || bytes.length == 0) throw new IOException("empty object");
        ShotFormat format = PtCodec.sniff(bytes);
        String name = ShotNaming.fileName(format, takenAtMs);

        ContentValues cv = new ContentValues();
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        cv.put(MediaStore.MediaColumns.MIME_TYPE, format.mime);
        cv.put(MediaStore.MediaColumns.RELATIVE_PATH, ALBUM);
        cv.put(MediaStore.MediaColumns.DATE_TAKEN, takenAtMs);
        cv.put(MediaStore.MediaColumns.IS_PENDING, 1);

        Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
        if (uri == null) throw new IOException("MediaStore insert returned null");

        try {
            OutputStream out = resolver.openOutputStream(uri);
            if (out == null) throw new IOException("openOutputStream returned null");
            try {
                out.write(bytes);
            } finally {
                out.close();
            }
            ContentValues publish = new ContentValues();
            publish.put(MediaStore.MediaColumns.IS_PENDING, 0);
            int rows = resolver.update(uri, publish, null, null);
            if (rows < 1) {
                throw new IOException("publishing IS_PENDING updated " + rows + " rows");
            }
        } catch (Throwable t) {
            try {
                resolver.delete(uri, null, null);
            } catch (Throwable ignored) {
                // nothing else we can do; the row is at least not shown twice
            }
            throw t instanceof IOException ? (IOException) t : new IOException(t);
        }

        return new Shot(ContentUris.parseId(uri), uri.toString(), name, bytes.length, takenAtMs,
                format);
    }

    /**
     * Prefer the capture time recorded by the camera (EXIF DateTimeOriginal)
     * over the time we happened to pull the object. Falls back for RAW, which
     * has no parseable EXIF here.
     */
    public static long takenAtOf(byte[] bytes, long fallbackMs) {
        if (PtCodec.sniff(bytes) != ShotFormat.JPEG) return fallbackMs;
        try (java.io.ByteArrayInputStream in = new java.io.ByteArrayInputStream(bytes)) {
            // getDateTimeOriginal() is API 31+, so read the tag and parse it here.
            android.media.ExifInterface exif = new android.media.ExifInterface(in);
            String value = exif.getAttribute(android.media.ExifInterface.TAG_DATETIME_ORIGINAL);
            if (value == null) {
                value = exif.getAttribute(android.media.ExifInterface.TAG_DATETIME);
            }
            if (value != null) {
                java.text.SimpleDateFormat fmt =
                        new java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US);
                java.util.Date date = fmt.parse(value.trim());
                if (date != null && date.getTime() > 0) return date.getTime();
            }
        } catch (Throwable ignored) {
            // no EXIF / unreadable: the pull time is a fine approximation
        }
        return fallbackMs;
    }

    /** Newest first. Empty on any query failure -- the gallery then shows its empty state. */
    public List<Shot> recent() {
        String[] projection = {
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_TAKEN,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.RELATIVE_PATH
        };
        String selection = MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?";
        String[] args = {ALBUM + "%"};
        String order = MediaStore.MediaColumns.DATE_TAKEN + " DESC, "
                + MediaStore.MediaColumns.DATE_ADDED + " DESC";

        List<Shot> out = new ArrayList<>();
        try (android.database.Cursor c = resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, projection, selection, args, order)) {
            if (c == null) return out;
            int idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID);
            int nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);
            int sizeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE);
            int takenCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN);
            int addedCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED);
            int mimeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE);
            int pathCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH);
            while (c.moveToNext()) {
                String path = c.getString(pathCol);
                if (!inAlbum(path)) continue;
                String name = c.getString(nameCol);
                String mime = c.getString(mimeCol);
                long taken = c.getLong(takenCol);
                if (taken <= 0) taken = c.getLong(addedCol) * 1000L;
                long id = c.getLong(idCol);
                Uri uri = ContentUris.withAppendedId(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id);
                out.add(new Shot(id, uri.toString(), name, c.getLong(sizeCol), taken,
                        formatOf(mime, name)));
            }
        } catch (Throwable ignored) {
            return out;
        }
        out.sort((a, b) -> Long.compare(b.takenAtMs, a.takenAtMs));
        return out;
    }

    public Shot latest() {
        List<Shot> all = recent();
        return all.isEmpty() ? null : all.get(0);
    }

    /**
     * A large preview for the shutter screen. MediaStore's loadThumbnail often
     * returns the small EXIF thumbnail, which looks like a stamp in a big card;
     * decode the JPEG itself for that one.
     */
    public Bitmap preview(Shot shot, int px) {
        if (shot == null) return null;
        if (shot.format == ShotFormat.JPEG) {
            try {
                Bitmap b = decodeSampled(Uri.parse(shot.uri), px);
                if (b != null) return b;
            } catch (Throwable ignored) {
                // fall through to the MediaStore thumbnail
            }
        }
        return thumbnail(shot, px);
    }

    /**
     * A square-friendly source image for a tile. JPEGs are decoded here rather
     * than asking MediaStore for a square thumbnail: some OEM providers pad the
     * result with black bars, which show up as letterboxing the moment a skin
     * puts the photo on paper (2026-12-07, OnePlus / Android 16). A sampled
     * decode keeps the real aspect ratio; the grid's CENTER_CROP then squares it.
     */
    public Bitmap thumbnail(Shot shot, int px) {
        if (shot == null || px <= 0) return null;
        Uri uri = Uri.parse(shot.uri);
        if (shot.format == ShotFormat.JPEG) {
            try {
                Bitmap decoded = decodeSampled(uri, px);
                if (decoded != null) return decoded;
            } catch (Throwable ignored) {
                // fall through to the MediaStore thumbnail
            }
        }
        try {
            return resolver.loadThumbnail(uri, new Size(px, px), null);
        } catch (Throwable ignored) {
            // ARW often has no system thumbnail at all
            return null;
        }
    }

    /** ACTION_VIEW into whatever editor the user has. */
    public Intent openIntent(Shot shot) {
        return new Intent(Intent.ACTION_VIEW)
                .setDataAndType(Uri.parse(shot.uri), shot.format.mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }

    public static String albumRelativePath() {
        return Environment.DIRECTORY_PICTURES + "/A6300";
    }

    public static String totalLabel(long bytes) {
        if (bytes >= 1073741824L) {
            return String.format(Locale.US, "%.2f GB", bytes / 1073741824.0);
        }
        return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
    }

    public static String totalLabel(List<Shot> shots) {
        long bytes = 0;
        for (Shot s : shots) bytes += s.size;
        return totalLabel(bytes);
    }

    private static boolean inAlbum(String path) {
        if (path == null) return false;
        return path.equals(ALBUM) || path.startsWith(ALBUM_PREFIX);
    }

    private static ShotFormat formatOf(String mime, String name) {
        String m = mime == null ? "" : mime.toLowerCase(Locale.US);
        if (m.contains("jpeg") || m.contains("jpg")) return ShotFormat.JPEG;
        if (m.contains("arw") || m.contains("x-sony")) return ShotFormat.ARW;
        String n = name == null ? "" : name.toLowerCase(Locale.US);
        if (n.endsWith(".jpg")) return ShotFormat.JPEG;
        if (n.endsWith(".arw")) return ShotFormat.ARW;
        return ShotFormat.UNKNOWN;
    }

    private Bitmap decodeSampled(Uri uri, int px) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) return null;
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0) return null;
        int sample = 1;
        while (bounds.outWidth / (sample * 2) >= px) sample *= 2;

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) return null;
            return BitmapFactory.decodeStream(in, null, opts);
        }
    }
}
