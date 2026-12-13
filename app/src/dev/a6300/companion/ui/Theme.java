package dev.a6300.companion.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;

/**
 * Design tokens for the current skin.
 *
 * <p>One theme instance is built from a {@link Style}; the screens never reach
 * for {@code R.color} directly, so switching skins is "new Theme(Style) +
 * rebuild the views" and nothing else. A's palette is mirrored in
 * {@code res/values/colors.xml} for the launcher icon and the window theme.
 */
public final class Theme {

    public final Style style;

    public final int bg;
    public final int surface;
    public final int surface2;
    public final int line;
    public final int text;
    public final int muted;
    public final int accent;
    public final int accentPressed;
    public final int onAccent;
    public final int ok;
    public final int err;
    public final int warn;

    private final Context ctx;
    private final DisplayMetrics dm;
    private final Typeface regular;
    private final Typeface medium;
    private final Typeface mono;
    private final Typeface serif;
    private final Typeface serifBold;
    private final Typeface casual;
    private final Typeface casualBold;

    public Theme(Context ctx, Style style) {
        this.ctx = ctx.getApplicationContext();
        this.dm = ctx.getResources().getDisplayMetrics();
        this.style = style;
        bg = style.bg;
        surface = style.surface;
        surface2 = style.surface2;
        line = style.line;
        text = style.text;
        muted = style.muted;
        accent = style.accent;
        accentPressed = style.accentPressed;
        onAccent = style.onAccent;
        ok = style.ok;
        err = style.err;
        warn = style.warn;
        regular = Typeface.create("sans-serif", Typeface.NORMAL);
        medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        mono = Typeface.create("monospace", Typeface.NORMAL);
        serif = Typeface.create("serif", Typeface.NORMAL);
        serifBold = Typeface.create("serif", Typeface.BOLD);
        // "casual" is Android's handwriting-ish latin family; CJK falls back
        casual = Typeface.create("casual", Typeface.NORMAL);
        casualBold = Typeface.create("casual", Typeface.BOLD);
    }

    public Context context() {
        return ctx;
    }

    public boolean light() {
        return style.light;
    }

    /** Screen titles: serif for 印相, mono for 仪器, medium sans for 暗房. */
    public Typeface display() {
        if (style.sketch) return casualBold;
        if (style.serif) return serifBold;
        if (style.monoLabels) return mono;
        return medium;
    }

    /** Numbers and dates: serif figures for 印相, mono telemetry for 仪器. */
    public Typeface figure() {
        if (style.sketch) return casual;
        if (style.serif) return serif;
        if (style.monoLabels) return mono;
        return medium;
    }

    /** Small labels above a value / beside a control. */
    public Typeface label() {
        if (style.sketch) return casual;
        return style.monoLabels ? mono : medium;
    }

    public Typeface regular() {
        return regular;
    }

    public Typeface medium() {
        return medium;
    }

    public Typeface mono() {
        return mono;
    }

    public int dp(float v) {
        return (int) (v * dm.density + 0.5f);
    }

    /** Corner radius in pixels, clamped by the skin's ceiling. */
    public int radius(float radiusDp) {
        return dp(Math.min(radiusDp, style.radiusCap));
    }

    public int alpha(int color, float fraction) {
        int a = (int) (Color.alpha(color) * Math.max(0f, Math.min(1f, fraction)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    public Drawable round(int color, float radiusDp) {
        return round(color, 0, 0f, radiusDp);
    }

    public Drawable round(int color, int strokeColor, float strokeDp, float radiusDp) {
        if (style.sketch) {
            // every filled shape gets an ink edge, even when the caller only
            // asked for a fill: that outline is what makes the skin drawn
            int edge = Color.alpha(strokeColor) == 0
                    ? alpha(style.text, 0.38f) : strokeColor;
            float width = Math.max(1f, dp(strokeDp <= 0f ? 1f : strokeDp));
            return new SketchBox(color, edge, width, radius(radiusDp));
        }
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radius(radiusDp));
        if (strokeDp > 0f) d.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
        return d;
    }

    /**
     * Thumbnail backing. Unlike {@link #round}, this ignores the skin's corner
     * ceiling: a 1:1 thumbnail is rounded the same way in every skin, because
     * the photo itself is clipped by this shape.
     */
    public Drawable thumb(int color, float radiusDp) {
        if (style.sketch) {
            return new SketchBox(color, 0, 0f, dp(radiusDp));
        }
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    /** A fill with no edge, even on the sketch skins (for content that will
     *  be framed separately). */
    public Drawable fill(int color, float radiusDp) {
        if (style.sketch) {
            return new SketchBox(color, 0, 0f, radius(radiusDp));
        }
        return round(color, radiusDp);
    }

    public Drawable pill(int color) {
        return round(color, 999f);
    }

    public Drawable pill(int color, int strokeColor, float strokeDp) {
        return round(color, strokeColor, strokeDp, 999f);
    }

    public Drawable verticalGradient(int top, int bottom, float radiusDp) {
        if (style.sketch) return round(top, radiusDp);
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[]{top, bottom});
        d.setCornerRadius(radius(radiusDp));
        return d;
    }
}
