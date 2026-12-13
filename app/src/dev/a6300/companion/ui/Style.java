package dev.a6300.companion.ui;

/**
 * The three looks from the sketches: A 暗房 (default), B 印相, C 仪器.
 *
 * <p>Pure data -- no Android types -- so the palettes, the labels and the
 * shape choices can be tested on the JVM. {@link Theme} turns a style into
 * typefaces, drawables and pixels; the screens only ask for tokens. A style may
 * change colour, type, corner radius and which gallery shape is drawn
 * (grid / contact sheet / list). It never reaches the protocol layer: the
 * camera link is exactly the same in all three.
 */
public final class Style {

    public enum Kind {
        DARKROOM, PAPER, INSTRUMENT, SKETCH
    }

    /** How the gallery lays a day out. */
    public enum Gallery {
        GRID, CONTACT_SHEET, LIST
    }

    public static final Style DARKROOM = new Style(darkroom());
    public static final Style PAPER = new Style(paper());
    public static final Style INSTRUMENT = new Style(instrument());
    /** 手绘·亮: pencil on paper. */
    public static final Style SKETCH_LIGHT = new Style(sketchLight());
    /** 手绘·暗: chalk on slate. */
    public static final Style SKETCH_DARK = new Style(sketchDark());

    public static final Style[] ALL = {DARKROOM, PAPER, INSTRUMENT, SKETCH_LIGHT, SKETCH_DARK};

    // ---- identity
    public final Kind kind;
    /** A / B / C: what the little switcher shows. */
    public final String letter;
    public final String name;
    /** One line, shown in the style picker. */
    public final String note;

    // ---- palette
    public final int bg;
    public final int surface;
    public final int surface2;
    public final int line;
    public final int text;
    public final int muted;
    public final int accent;
    public final int accentPressed;
    /** Text/icon colour on top of the accent fill. */
    public final int onAccent;
    public final int ok;
    public final int err;
    public final int warn;

    // ---- shape and type
    /** Corner-radius ceiling: A keeps the caller's value, B/C square it off. */
    public final float radiusCap;
    public final boolean light;
    /** Serif display face (B). */
    public final boolean serif;
    /** Monospace labels and figures (C). */
    public final boolean monoLabels;
    /** Small-cap labels: callers upper-case latin and space it out. */
    public final boolean caps;
    /** Segmented transfer bar (C). */
    public final boolean segmented;
    /** Wobbly ink outlines, paper fill, handwritten latin (D/E). */
    public final boolean sketch;
    public final Gallery gallery;
    /** Wider cells for a contact sheet; ignored by the list. */
    public final int galleryTargetDp;
    /** Three labels: imported / last size / rate. */
    public final String[] statLabels;

    private Style(Spec s) {
        kind = s.kind;
        letter = s.letter;
        name = s.name;
        note = s.note;
        bg = s.bg;
        surface = s.surface;
        surface2 = s.surface2;
        line = s.line;
        text = s.text;
        muted = s.muted;
        accent = s.accent;
        accentPressed = s.accentPressed;
        onAccent = s.onAccent;
        ok = s.ok;
        err = s.err;
        warn = s.warn;
        radiusCap = s.radiusCap;
        light = s.light;
        serif = s.serif;
        monoLabels = s.monoLabels;
        caps = s.caps;
        segmented = s.segmented;
        sketch = s.sketch;
        gallery = s.gallery;
        galleryTargetDp = s.galleryTargetDp;
        statLabels = s.statLabels.clone();
    }

    public boolean is(Kind k) {
        return kind == k;
    }

    /** Unknown or absent values fall back instead of throwing. */
    public static Style byLetter(String letter, Style fallback) {
        if (letter != null) {
            for (Style s : ALL) {
                if (s.letter.equals(letter)) return s;
            }
            for (Style s : ALL) {
                if (s.name.equals(letter) || s.kind.name().equalsIgnoreCase(letter)) return s;
            }
        }
        return fallback;
    }

    /** WCAG relative-luminance contrast ratio, for the palette checks. */
    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        double hi = Math.max(la, lb);
        double lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    private static double luminance(int color) {
        return 0.2126 * channel((color >> 16) & 0xFF)
                + 0.7152 * channel((color >> 8) & 0xFF)
                + 0.0722 * channel(color & 0xFF);
    }

    private static double channel(int v) {
        double c = v / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    // ------------------------------------------------------------- specs

    private static Spec darkroom() {
        Spec s = new Spec(Kind.DARKROOM, "A", "暗房", "近黑 + 暖橙 · 相机旁的默认");
        s.bg = 0xFF0A0C10;          // mirrors res/values/colors.xml
        s.surface = 0xFF12161D;
        s.surface2 = 0xFF1A202B;
        s.line = 0x1FFFFFFF;
        s.text = 0xFFEDF1F7;
        s.muted = 0xFF8B94A3;
        s.accent = 0xFFFF5A2B;
        s.accentPressed = 0xFFF0491C;
        s.onAccent = 0xFFFFFFFF;
        s.ok = 0xFF35D07F;
        s.err = 0xFFFF4D4F;
        s.warn = 0xFFFFB020;
        s.radiusCap = 999f;
        s.gallery = Gallery.GRID;
        s.galleryTargetDp = 190;
        s.statLabels = new String[]{"本次导入", "最近一张", "速度"};
        return s;
    }

    private static Spec paper() {
        Spec s = new Spec(Kind.PAPER, "B", "印相", "纸面 + 衬线 · contact sheet");
        s.bg = 0xFFF2EDE2;
        s.surface = 0xFFFBF7EC;
        s.surface2 = 0xFFE6DDCB;
        s.line = 0x33241C12;
        s.text = 0xFF1B1712;
        s.muted = 0xFF6E6455;
        s.accent = 0xFFB8371C;
        s.accentPressed = 0xFF9A2C14;
        s.onAccent = 0xFFFFF7EC;
        s.ok = 0xFF3E6B4A;
        s.err = 0xFFA93223;
        s.warn = 0xFF8C5E12;
        s.radiusCap = 4f;
        s.light = true;
        s.serif = true;
        s.caps = true;
        s.gallery = Gallery.CONTACT_SHEET;
        s.galleryTargetDp = 300;
        s.statLabels = new String[]{"ROLL", "LAST", "RATE"};
        return s;
    }

    private static Spec instrument() {
        Spec s = new Spec(Kind.INSTRUMENT, "C", "仪器", "石墨 + 等宽 · 遥测列表");
        s.bg = 0xFF0A0E10;
        s.surface = 0xFF101619;
        s.surface2 = 0xFF161E22;
        s.line = 0x1FFFFFFF;
        s.text = 0xFFD7E3E6;
        s.muted = 0xFF7E9099;
        s.accent = 0xFF45E08C;
        s.accentPressed = 0xFF2FC978;
        s.onAccent = 0xFF04140B;
        s.ok = 0xFF45E08C;
        s.err = 0xFFFF5D62;
        s.warn = 0xFFE7BC52;
        s.radiusCap = 2f;
        s.monoLabels = true;
        s.caps = true;
        s.segmented = true;
        s.gallery = Gallery.LIST;
        s.galleryTargetDp = 0;
        s.statLabels = new String[]{"IMPORTED", "LAST", "RATE"};
        return s;
    }

    private static Spec sketchLight() {
        Spec s = new Spec(Kind.SKETCH, "D", "手绘·亮", "铅笔写在纸上 · 手绘边框");
        s.bg = 0xFFF4EFE3;
        s.surface = 0xFFFCF8ED;
        s.surface2 = 0xFFE8DFCC;
        s.line = 0x55241C12;
        s.text = 0xFF23201A;
        s.muted = 0xFF6B6151;
        s.accent = 0xFFB23A2E;
        s.accentPressed = 0xFF952C22;
        s.onAccent = 0xFFFFF8EA;
        s.ok = 0xFF3F6B4A;
        s.err = 0xFFA93223;
        s.warn = 0xFF8C5E12;
        s.radiusCap = 18f;
        s.light = true;
        s.caps = true;
        s.sketch = true;
        s.gallery = Gallery.GRID;
        s.galleryTargetDp = 190;
        s.statLabels = new String[]{"本次导入", "最近一张", "速度"};
        return s;
    }

    private static Spec sketchDark() {
        Spec s = new Spec(Kind.SKETCH, "E", "手绘·暗", "粉笔写在石墨板上 · 手绘边框");
        s.bg = 0xFF171A1D;
        s.surface = 0xFF1E2226;
        s.surface2 = 0xFF262B30;
        s.line = 0x40F0EBDF;
        s.text = 0xFFF0EBDF;
        s.muted = 0xFF9AA1A5;
        s.accent = 0xFFE8B44A;
        s.accentPressed = 0xFFCF9B33;
        s.onAccent = 0xFF1A1610;
        s.ok = 0xFF8FD3A8;
        s.err = 0xFFE4766B;
        s.warn = 0xFFE8B44A;
        s.radiusCap = 18f;
        s.caps = true;
        s.sketch = true;
        s.gallery = Gallery.GRID;
        s.galleryTargetDp = 190;
        s.statLabels = new String[]{"本次导入", "最近一张", "速度"};
        return s;
    }

    /** Mutable only while the five constants are being built. */
    private static final class Spec {
        final Kind kind;
        final String letter;
        final String name;
        final String note;

        int bg;
        int surface;
        int surface2;
        int line;
        int text;
        int muted;
        int accent;
        int accentPressed;
        int onAccent;
        int ok;
        int err;
        int warn;

        float radiusCap = 999f;
        boolean light;
        boolean serif;
        boolean monoLabels;
        boolean caps;
        boolean segmented;
        boolean sketch;
        Gallery gallery = Gallery.GRID;
        int galleryTargetDp = 190;
        String[] statLabels = {"", "", ""};

        Spec(Kind kind, String letter, String name, String note) {
            this.kind = kind;
            this.letter = letter;
            this.name = name;
            this.note = note;
        }
    }

}
