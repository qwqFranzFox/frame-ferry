package dev.a6300.companion.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.a6300.companion.R;
import dev.a6300.companion.core.ShotFormat;
import dev.a6300.companion.data.Capture;
import dev.a6300.companion.data.DayGroup;
import dev.a6300.companion.data.Shot;
import dev.a6300.companion.data.ShotGroups;
import dev.a6300.companion.data.ShotStore;

/**
 * 图库: the album at Pictures/A6300, grouped by the day it was shot.
 *
 * One tile is one shutter press: a RAW+JPEG shot is merged into a single cell
 * badged RJ, and a lone file is badged J or R. A tap opens what the camera
 * wrote first (the JPEG); a long press offers both files.
 *
 * The screen is a plain ScrollView + LinearLayout grid (no AndroidX in this
 * project). MediaStore work happens on a background executor; the store is the
 * only thing that knows about cursors and thumbnails.
 */
public final class GalleryScreen extends LinearLayout {

    public interface Listener {
        void onOpenShot(Shot shot);

        /** The A/B/C badge in the header was tapped. */
        void onStyleRequested();
    }

    /** How many tiles one pass renders; wider grids hold bigger tiles. */
    private static final int RENDER_LIMIT = 96;
    private static final int RENDER_LIMIT_WIDE = 60;
    private static final int GAP_DP = 6;
    /** Largest thumbnail we ask MediaStore for (a tablet cell is ~500 px). */
    private static final int THUMB_MAX_PX = 448;

    private final Theme t;
    private final ShotStore store;
    private final Listener listener;

    private final TextView subtitle;
    private final ScrollView scroll;
    private final LinearLayout content;
    private final LinearLayout empty;
    private final ExecutorService io = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> thumbs;
    private final int renderLimit;

    private int generation;
    private boolean loading;
    private volatile boolean detached;

    public GalleryScreen(Context c, Theme t, ShotStore store, Listener listener) {
        super(c);
        this.t = t;
        this.store = store;
        this.listener = listener;
        this.renderLimit = Breakpoints.wide(c) ? RENDER_LIMIT_WIDE : RENDER_LIMIT;
        setOrientation(VERTICAL);
        setBackgroundColor(t.bg);
        setPadding(t.dp(16), t.dp(8), t.dp(16), 0);

        int cacheBytes = (int) Math.min(Runtime.getRuntime().maxMemory() / 8,
                32L * 1024 * 1024);
        thumbs = new LruCache<String, Bitmap>(cacheBytes) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };

        LinearLayout head = Widgets.row(c);
        TextView heading = Widgets.display(c, t,
                t.style.is(Style.Kind.INSTRUMENT) ? "GALLERY" : "图库",
                t.style.is(Style.Kind.PAPER) ? 30f
                        : t.style.is(Style.Kind.INSTRUMENT) ? 15f : 25f,
                t.text);
        if (t.style.is(Style.Kind.INSTRUMENT)) heading.setLetterSpacing(0.18f);
        head.addView(heading);
        head.addView(Widgets.spacer(c));
        TextView album = Widgets.label(c, t, ShotStore.ALBUM, 9.5f, t.muted);
        album.setBackground(t.style.is(Style.Kind.DARKROOM)
                ? t.pill(t.surface)
                : t.round(0x00000000, t.line, 1f, 4));
        album.setPadding(t.dp(10), t.dp(5), t.dp(10), t.dp(5));
        album.setClickable(true);
        album.setOnClickListener(v -> refresh());
        head.addView(album);
        TextView styleBadge = Widgets.styleBadge(c, t, t.style.letter);
        styleBadge.setOnClickListener(v -> listener.onStyleRequested());
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(t.dp(28), t.dp(28));
        badgeLp.leftMargin = t.dp(8);
        head.addView(styleBadge, badgeLp);
        addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        subtitle = Widgets.label(c, t, "按拍摄日期分组", 10f, t.muted);
        subtitle.setLineSpacing(t.dp(3), 1f);
        subtitle.setPadding(0, t.dp(6), 0, t.dp(10));
        addView(subtitle);

        scroll = new ScrollView(c);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, 0, 0, t.dp(12));
        content = Widgets.column(c);
        scroll.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        empty = Widgets.column(c);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, t.dp(70), 0, t.dp(20));
        empty.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ImageView mark = new ImageView(c);
        mark.setImageResource(R.drawable.brand_hand);
        mark.setAlpha(0.3f);
        mark.setColorFilter(t.style.is(Style.Kind.INSTRUMENT) ? t.accent : t.text);
        empty.addView(mark, new LinearLayout.LayoutParams(t.dp(84), t.dp(69)));
        TextView title = Widgets.display(c, t,
                t.style.is(Style.Kind.INSTRUMENT) ? "NO FRAMES" : "还没有照片", 14f, t.text);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, t.dp(14), 0, 0);
        empty.addView(title);
        TextView sub = Widgets.text(c, t,
                t.style.is(Style.Kind.INSTRUMENT)
                        ? "等待相机推来 0xC201"
                        : "在相机上按快门，照片会自动出现在这里", 11f, t.muted);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, t.dp(6), 0, 0);
        empty.addView(sub);

        showEmpty("按拍摄日期分组");
    }

    /** Reload from MediaStore. Safe to call on every tab switch. */
    public void refresh() {
        if (loading || detached) return;
        loading = true;
        final int gen = ++generation;
        if (content.getChildCount() == 0) {
            content.removeAllViews();
            TextView loadingView = Widgets.text(getContext(), t, "正在读取图库…", 11f, t.muted);
            loadingView.setPadding(0, t.dp(40), 0, 0);
            content.addView(loadingView);
        }
        runIo(() -> {
            List<Capture> all = Capture.of(store.recent());
            List<Capture> visible = all.size() > renderLimit
                    ? all.subList(0, renderLimit) : all;
            List<DayGroup> groups = ShotGroups.byDay(visible, ZoneId.systemDefault());
            final int total = all.size();
            long bytes = 0;
            for (Capture c : all) bytes += c.totalBytes();
            final String summary = summaryText(total, bytes)
                    + (total > renderLimit ? " · 显示最近 " + renderLimit + " 张" : "");
            main.post(() -> {
                if (gen != generation) return;
                loading = false;
                render(groups, total, summary);
            });
        });
    }

    private void render(List<DayGroup> groups, int total, String summary) {
        content.removeAllViews();
        setSubtitle(summary);
        if (groups.isEmpty()) {
            content.addView(empty);
            return;
        }

        LocalDate today = LocalDate.now();
        if (t.style.is(Style.Kind.INSTRUMENT)) {
            renderList(groups, today);
        } else if (t.style.is(Style.Kind.PAPER)) {
            renderSheet(groups, today);
        } else {
            renderGrid(groups, today);
        }
        if (total > renderLimit) {
            TextView note = Widgets.text(getContext(), t,
                    "还有 " + (total - renderLimit) + " 张更早的照片未显示", 9.5f, t.muted);
            note.setPadding(0, t.dp(10), 0, t.dp(8));
            content.addView(note);
        }
    }

    private void renderGrid(List<DayGroup> groups, LocalDate today) {
        int columns = columnCount();
        int cell = cellSize(columns);
        for (DayGroup group : groups) {
            content.addView(sectionHeader(group, today));
            List<Capture> captures = group.captures;
            for (int i = 0; i < captures.size(); i += columns) {
                LinearLayout row = Widgets.row(getContext());
                row.setGravity(Gravity.TOP);
                for (int k = 0; k < columns; k++) {
                    int index = i + k;
                    LinearLayout.LayoutParams lp =
                            new LinearLayout.LayoutParams(cell, cell);
                    lp.rightMargin = k < columns - 1 ? t.dp(GAP_DP) : 0;
                    lp.bottomMargin = t.dp(GAP_DP);
                    if (index < captures.size()) {
                        row.addView(cell(captures.get(index), cell), lp);
                    } else {
                        row.addView(new View(getContext()), lp);
                    }
                }
                content.addView(row);
            }
        }
    }

    // ------------------------------------------------- contact sheet / list

    private void renderSheet(List<DayGroup> groups, LocalDate today) {
        int columns = Math.max(2, GridView.columns(availableWidth(),
                t.dp(t.style.galleryTargetDp), 2));
        int gap = t.dp(8);
        int cell = Math.max(t.dp(90), GridView.cellSize(availableWidth(), columns, gap));
        int frame = 0;
        for (DayGroup group : groups) {
            content.addView(sheetHeader(group, today), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            content.addView(sprocket());
            List<Capture> captures = group.captures;
            for (int i = 0; i < captures.size(); i += columns) {
                LinearLayout row = Widgets.row(getContext());
                row.setGravity(Gravity.TOP);
                for (int k = 0; k < columns; k++) {
                    int index = i + k;
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cell, cell);
                    lp.rightMargin = k < columns - 1 ? gap : 0;
                    lp.bottomMargin = gap;
                    if (index < captures.size()) {
                        row.addView(sheetCell(captures.get(index), cell, ++frame), lp);
                    } else {
                        row.addView(new View(getContext()), lp);
                    }
                }
                content.addView(row);
            }
            content.addView(sprocket());
        }
    }

    private View sheetHeader(DayGroup group, LocalDate today) {
        LinearLayout box = Widgets.column(getContext());
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        boxLp.topMargin = t.dp(16);
        box.setLayoutParams(boxLp);

        LinearLayout row = Widgets.row(getContext());
        row.addView(Widgets.display(getContext(), t,
                ShotGroups.dayTitle(group.day, today), 21f, t.text));
        TextView meta = Widgets.label(getContext(), t, sheetDay(group.day), 9f, t.muted);
        meta.setPadding(t.dp(8), t.dp(3), 0, 0);
        row.addView(meta);
        row.addView(Widgets.spacer(getContext()));
        row.addView(Widgets.mono(getContext(), t,
                String.format(Locale.US, "%02d f", group.count()), 9f, t.muted));
        box.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View rule = new View(getContext());
        rule.setBackgroundColor(t.alpha(t.text, 0.45f));
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, t.dp(1)));
        ruleLp.topMargin = t.dp(7);
        box.addView(rule, ruleLp);
        return box;
    }

    /** "SAT · DEC 6", upper-cased: the contact sheet's margin note. */
    private String sheetDay(LocalDate day) {
        long at = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        return new SimpleDateFormat("EEE · MMM d", Locale.US)
                .format(new Date(at)).toUpperCase(Locale.US);
    }

    private View sheetCell(final Capture capture, int size, int frame) {
        FrameLayout matte = new FrameLayout(getContext());
        matte.setBackground(t.thumb(t.surface2, 12));
        matte.setClipToOutline(true);
        matte.setClickable(true);
        matte.setFocusable(true);

        FrameLayout photo = new FrameLayout(getContext());
        photo.setBackgroundColor(t.surface2);
        photo.setClipToOutline(true);
        ImageView image = new ImageView(getContext());
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.addView(image, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        loadThumb(image, capture.primary, Math.min(size, THUMB_MAX_PX));

        if (capture.primary.format != ShotFormat.JPEG) {
            TextView mark = Widgets.mono(getContext(), t,
                    capture.primary.format == ShotFormat.ARW ? "ARW" : "FILE",
                    8.5f, t.alpha(t.muted, 0.8f));
            photo.addView(mark, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER));
        }
        matte.addView(photo, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView number = Widgets.mono(getContext(), t,
                String.format(Locale.US, "%02d", frame), 8f, t.surface);
        number.setBackground(t.round(t.text, 1));
        number.setPadding(t.dp(4), t.dp(1), t.dp(4), t.dp(1));
        FrameLayout.LayoutParams numberLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        numberLp.rightMargin = t.dp(9);
        numberLp.bottomMargin = t.dp(9);
        matte.addView(number, numberLp);

        TextView kind = Widgets.mono(getContext(), t, capture.label(), 6.5f,
                capture.hasRaw() ? t.accent : t.text);
        kind.setBackground(t.round(t.surface, 1));
        kind.setPadding(t.dp(3), t.dp(1), t.dp(3), t.dp(1));
        FrameLayout.LayoutParams kindLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        kindLp.leftMargin = t.dp(9);
        kindLp.topMargin = t.dp(9);
        matte.addView(kind, kindLp);

        matte.setContentDescription(capture.describe());
        matte.setOnClickListener(v -> listener.onOpenShot(capture.primary));
        matte.setOnLongClickListener(v -> {
            showActions(capture);
            return true;
        });
        return matte;
    }

    private View sprocket() {
        Sprocket strip = new Sprocket(getContext(), t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, t.dp(11));
        lp.topMargin = t.dp(6);
        strip.setLayoutParams(lp);
        return strip;
    }

    private void renderList(List<DayGroup> groups, LocalDate today) {
        for (DayGroup group : groups) {
            content.addView(listHeader(group, today), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            for (Capture capture : group.captures) {
                content.addView(listRow(capture));
            }
        }
    }

    private View listHeader(DayGroup group, LocalDate today) {
        LinearLayout box = Widgets.column(getContext());
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        boxLp.topMargin = t.dp(16);
        box.setLayoutParams(boxLp);

        LinearLayout row = Widgets.row(getContext());
        TextView code = Widgets.mono(getContext(), t, listDay(group.day, today), 9.5f, t.text);
        code.setLetterSpacing(0.1f);
        row.addView(code);
        row.addView(Widgets.spacer(getContext()));
        row.addView(Widgets.mono(getContext(), t,
                String.format(Locale.US, "%02d", group.count()), 9f, t.muted));
        box.addView(row);

        View rule = new View(getContext());
        rule.setBackgroundColor(t.alpha(t.accent, 0.55f));
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, t.dp(1)));
        ruleLp.topMargin = t.dp(6);
        box.addView(rule, ruleLp);
        return box;
    }

    private View listRow(final Capture capture) {
        LinearLayout box = Widgets.column(getContext());

        LinearLayout row = Widgets.row(getContext());
        row.setPadding(0, t.dp(9), 0, t.dp(9));
        row.setClickable(true);
        row.setFocusable(true);

        FrameLayout thumb = new FrameLayout(getContext());
        thumb.setBackground(t.thumb(t.surface2, 8));
        thumb.setClipToOutline(true);
        ImageView image = new ImageView(getContext());
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.addView(image, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        loadThumb(image, capture.primary, t.dp(58) * 2);
        if (capture.primary.format != ShotFormat.JPEG) {
            TextView mark = Widgets.mono(getContext(), t,
                    capture.primary.format == ShotFormat.ARW ? "ARW" : "FILE",
                    8f, t.alpha(t.muted, 0.8f));
            thumb.addView(mark, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER));
        }
        row.addView(thumb, new LinearLayout.LayoutParams(t.dp(58), t.dp(58)));

        LinearLayout text = Widgets.column(getContext());
        text.setPadding(t.dp(12), 0, t.dp(8), 0);
        TextView name = Widgets.mono(getContext(), t, capture.primary.name, 9f, t.text);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        text.addView(name);
        TextView meta = Widgets.mono(getContext(), t,
                Shot.sizeLabel(capture.totalBytes()) + "  ·  "
                        + timeLabel(capture.takenAtMs()) + "  ·  " + capture.label(),
                8.5f, t.muted);
        meta.setPadding(0, t.dp(4), 0, 0);
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        text.addView(meta);
        row.addView(text, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tag = Widgets.label(getContext(), t, capture.label(), 7.5f,
                capture.hasRaw() ? t.accent : t.muted);
        tag.setBackground(t.round(0x00000000, t.line, 1f, 2));
        tag.setPadding(t.dp(6), t.dp(2), t.dp(6), t.dp(2));
        row.addView(tag);

        row.setContentDescription(capture.describe());
        row.setOnClickListener(v -> listener.onOpenShot(capture.primary));
        row.setOnLongClickListener(v -> {
            showActions(capture);
            return true;
        });
        box.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View rule = new View(getContext());
        rule.setBackgroundColor(t.alpha(t.line, 0.6f));
        box.addView(rule, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, t.dp(1))));
        return box;
    }

    /** "TODAY · 12-06": the instrument skin names days like a log file. */
    private String listDay(LocalDate day, LocalDate today) {
        String code = ShotGroups.dayCode(day, today);
        long at = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        return code + " · " + new SimpleDateFormat("MM-dd", Locale.US).format(new Date(at));
    }

    // ------------------------------------------------------------- skins

    private void setSubtitle(String summary) {
        if (t.style.is(Style.Kind.INSTRUMENT)) {
            subtitle.setText(summary + "\nPATH " + ShotStore.ALBUM.toUpperCase(Locale.US)
                    + " · GROUP BY DATE_TAKEN");
        } else {
            subtitle.setText(summary);
        }
    }

    private String summaryText(int total, long bytes) {
        if (total == 0) {
            if (t.style.is(Style.Kind.PAPER)) return "0 FRAMES · CONTACT SHEET";
            if (t.style.is(Style.Kind.INSTRUMENT)) return "0 ITEMS · 0 B";
            return "按拍摄日期分组";
        }
        String size = ShotStore.totalLabel(bytes);
        String frames = total == 1 ? " FRAME · " : " FRAMES · ";
        String items = total == 1 ? " ITEM · " : " ITEMS · ";
        if (t.style.is(Style.Kind.PAPER)) {
            return total + frames + size + " · CONTACT SHEET";
        }
        if (t.style.is(Style.Kind.INSTRUMENT)) return total + items + size;
        return "共 " + total + " 张 · " + size;
    }

    private View sectionHeader(DayGroup group, LocalDate today) {
        LinearLayout box = Widgets.column(getContext());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = t.dp(14);
        box.setLayoutParams(lp);

        LinearLayout row = Widgets.row(getContext());
        row.addView(Widgets.display(getContext(), t,
                ShotGroups.dayTitle(group.day, today),
                t.style.is(Style.Kind.SKETCH) ? 16f : 13f, t.text));
        TextView weekday = Widgets.label(getContext(), t,
                ShotGroups.weekday(group.day, Locale.getDefault()), 9.5f, t.muted);
        weekday.setPadding(t.dp(6), 0, 0, 0);
        row.addView(weekday);
        row.addView(Widgets.spacer(getContext()));
        row.addView(Widgets.label(getContext(), t,
                group.count() + " 张 · " + Shot.sizeLabel(group.totalBytes()), 9f, t.muted));
        box.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (t.style.is(Style.Kind.SKETCH)) {
            SketchRule rule = new SketchRule(getContext(), t.alpha(t.text, 0.55f));
            LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, t.dp(9));
            ruleLp.topMargin = t.dp(3);
            box.addView(rule, ruleLp);
        } else {
            View line = new View(getContext());
            line.setBackgroundColor(t.line);
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, t.dp(1)));
            lineLp.topMargin = t.dp(8);
            box.addView(line, lineLp);
        }
        return box;
    }

    private View cell(final Capture capture, int size) {
        boolean sketch = t.style.is(Style.Kind.SKETCH);
        FrameLayout frame = new FrameLayout(getContext());
        frame.setBackground(sketch ? t.fill(t.surface2, 12) : t.thumb(t.surface2, 12));
        if (sketch) {
            // square thumbnail bleeding to the tile edge; the drawn frame goes
            // on top so it is visible over the photo
            final float radius = t.radius(12);
            frame.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            frame.setForeground(t.round(0x00000000, t.alpha(t.text, 0.5f), 1.2f, 12));
        }
        frame.setClipToOutline(true);
        frame.setClickable(true);
        frame.setFocusable(true);

        ImageView image = new ImageView(getContext());
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(image, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        loadThumb(image, capture.primary, Math.min(size, THUMB_MAX_PX));

        // A RAW has no thumbnail here: keep the tile legible instead of blank.
        if (capture.primary.format != ShotFormat.JPEG) {
            TextView mark = Widgets.mono(getContext(), t,
                    capture.primary.format == ShotFormat.ARW ? "ARW" : "FILE",
                    9.5f, t.alpha(t.muted, 0.75f));
            frame.addView(mark, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER));
        }

        TextView badge = t.style.is(Style.Kind.SKETCH)
                ? Widgets.figure(getContext(), t, capture.label(), 7.5f,
                        capture.hasRaw() ? t.accent : t.text)
                : Widgets.mono(getContext(), t, capture.label(), 7f,
                        capture.hasRaw() ? t.accent : t.text);
        badge.setLetterSpacing(0.02f);
        badge.setBackground(t.round(t.alpha(t.bg, 0.82f), 5));
        badge.setPadding(t.dp(5), t.dp(2), t.dp(5), t.dp(2));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        blp.rightMargin = t.dp(5);
        blp.bottomMargin = t.dp(5);
        frame.addView(badge, blp);

        frame.setContentDescription(capture.describe());
        frame.setOnClickListener(v -> listener.onOpenShot(capture.primary));
        frame.setOnLongClickListener(v -> {
            showActions(capture);
            return true;
        });
        return frame;
    }

    /**
     * Long press: what this tile actually is, and a way to the RAW of a
     * RAW+JPEG shot (a tap opens the JPEG, which always has a viewer).
     *
     * A plain AlertDialog would put our rounded rows inside its own square
     * panel, so the sheet is a Dialog with our card: preview on top, rounded
     * corners clipped, dimmed background.
     */
    private void showActions(final Capture capture) {
        final Dialog dialog = new Dialog(getContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final int width = Math.min(getResources().getDisplayMetrics().widthPixels - t.dp(44),
                t.dp(400));

        boolean sketch = t.style.is(Style.Kind.SKETCH);

        LinearLayout card = Widgets.column(getContext());
        card.setBackground(sketch ? t.fill(t.surface, 20) : t.round(t.surface, 20));
        if (sketch) {
            // the photo bleeds to the card edge and is clipped by this outline;
            // the drawn frame goes on top (foreground) so it is not covered
            final float radius = t.radius(20);
            card.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            card.setForeground(t.round(0x00000000, t.alpha(t.text, 0.55f), 1.2f, 20));
        }
        card.setClipToOutline(true);

        // ---- preview: the capture as you saw it, 3:2 like the sensor
        FrameLayout preview = new FrameLayout(getContext());
        preview.setBackgroundColor(t.surface2);
        int previewHeight = Math.max(t.dp(110), width * 9 / 16);
        card.addView(preview, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, previewHeight));

        final Shot shown = capture.jpeg() != null ? capture.jpeg() : capture.primary;
        if (shown.format == ShotFormat.JPEG) {
            ImageView image = new ImageView(getContext());
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            preview.addView(image, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            loadPreview(image, shown, width);
        } else {
            TextView mark = Widgets.mono(getContext(), t,
                    capture.label() + "  ·  " + Shot.sizeLabel(capture.totalBytes()),
                    11f, t.alpha(t.muted, 0.8f));
            preview.addView(mark, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER));
        }

        // ---- text
        LinearLayout body = Widgets.column(getContext());
        body.setPadding(t.dp(18), t.dp(14), t.dp(18), t.dp(10));
        card.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout titleRow = Widgets.row(getContext());
        titleRow.addView(Widgets.medium(getContext(), t,
                "拍摄 " + timeLabel(capture.takenAtMs()), 15f, t.text));
        titleRow.addView(Widgets.spacer(getContext()));
        titleRow.addView(Widgets.mono(getContext(), t, capture.label(), 9f,
                capture.hasRaw() ? t.accent : t.muted));
        body.addView(titleRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView meta = Widgets.mono(getContext(), t,
                Shot.sizeLabel(capture.totalBytes()) + "  ·  "
                        + Capture.stem(capture.primary.name), 9.5f, t.muted);
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        meta.setPadding(0, t.dp(5), 0, t.dp(14));
        body.addView(meta);

        // ---- actions
        for (final Shot shot : capture.files()) {
            LinearLayout row = Widgets.row(getContext());
            row.setBackground(t.round(t.surface2, 12));
            row.setPadding(t.dp(14), 0, t.dp(14), 0);
            row.setClickable(true);
            row.setFocusable(true);
            row.addView(Widgets.medium(getContext(), t,
                    "打开 " + (shot.format == ShotFormat.ARW ? "RAW" : "JPEG"), 12.5f, t.text));
            row.addView(Widgets.spacer(getContext()));
            row.addView(Widgets.mono(getContext(), t, shot.sizeLabel(), 10f, t.muted));
            row.setOnClickListener(v -> {
                dialog.dismiss();
                listener.onOpenShot(shot);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, t.dp(46));
            lp.bottomMargin = t.dp(7);
            body.addView(row, lp);
        }

        TextView close = Widgets.text(getContext(), t, "关闭", 11f, t.muted);
        close.setGravity(Gravity.END);
        close.setPadding(0, t.dp(6), 0, t.dp(2));
        close.setClickable(true);
        close.setOnClickListener(v -> dialog.dismiss());
        body.addView(close, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dialog.setContentView(card);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.dimAmount = 0.62f;
            window.setAttributes(lp);
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    /** A larger preview than the grid thumbnail, without polluting its cache. */
    private void loadPreview(final ImageView image, final Shot shot, int px) {
        image.setTag(shot.uri);
        runIo(() -> {
            final Bitmap bmp = store.preview(shot, px);
            if (bmp == null) return;
            main.post(() -> {
                if (shot.uri.equals(image.getTag())) image.setImageBitmap(bmp);
            });
        });
    }

    private static String timeLabel(long atMs) {
        return new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date(atMs));
    }

    private void loadThumb(final ImageView image, final Shot shot, int px) {
        Bitmap cached = thumbs.get(shot.uri);
        if (cached != null) {
            image.setImageBitmap(cached);
            return;
        }
        image.setTag(shot.uri);
        runIo(() -> {
            final Bitmap bmp = store.thumbnail(shot, px);
            if (bmp == null) return;
            thumbs.put(shot.uri, bmp);
            main.post(() -> {
                if (shot.uri.equals(image.getTag()) && image.getParent() != null) {
                    image.setImageBitmap(bmp);
                }
            });
        });
    }

    /** Phones get 3 columns; a tablet gets as many ~190 dp tiles as fit. */
    private int columnCount() {
        return GridView.columns(availableWidth(), t.dp(GridView.TARGET_CELL_DP));
    }

    private int cellSize(int columns) {
        return Math.max(t.dp(64),
                GridView.cellSize(availableWidth(), columns, t.dp(GAP_DP)));
    }

    private int availableWidth() {
        int width = getWidth();
        if (width <= 0) width = getResources().getDisplayMetrics().widthPixels;
        return width - getPaddingLeft() - getPaddingRight();
    }

    private void showEmpty(String summary) {
        content.removeAllViews();
        setSubtitle(summary);
        content.addView(empty);
    }

    private void runIo(Runnable task) {
        if (detached) return;
        try {
            io.execute(task);
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // the screen is going away; no thumbnail or refresh matters anymore
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        detached = true;
        io.shutdownNow();
        thumbs.evictAll();
        super.onDetachedFromWindow();
    }
}
