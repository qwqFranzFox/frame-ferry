package dev.a6300.companion.data;

import dev.a6300.companion.core.ShotFormat;

import java.util.Locale;

/**
 * One imported object (a JPEG or an ARW), as the gallery and the shutter screen
 * see it. No Android types: this stays testable on the JVM.
 */
public final class Shot {

    public final long id;
    public final String uri;
    public final String name;
    public final long size;
    public final long takenAtMs;
    public final ShotFormat format;

    public Shot(long id, String uri, String name, long size, long takenAtMs, ShotFormat format) {
        this.id = id;
        this.uri = uri == null ? "" : uri;
        this.name = name == null ? "" : name;
        this.size = size;
        this.takenAtMs = takenAtMs;
        this.format = format == null ? ShotFormat.UNKNOWN : format;
    }

    public String sizeLabel() {
        return sizeLabel(size);
    }

    public static String sizeLabel(long bytes) {
        if (bytes < 0) return "—";
        if (bytes >= 1073741824L) {
            return String.format(Locale.US, "%.2f GB", bytes / 1073741824.0);
        }
        if (bytes >= 1048576L) {
            return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
        }
        if (bytes >= 1024L) {
            return String.format(Locale.US, "%.0f KB", bytes / 1024.0);
        }
        return bytes + " B";
    }

    @Override
    public String toString() {
        return name + " (" + sizeLabel() + ", " + format + ")";
    }
}
