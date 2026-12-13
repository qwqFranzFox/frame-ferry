package dev.a6300.companion.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small factory for the handful of widgets the two screens share. */
public final class Widgets {

    private Widgets() {
    }

    public static TextView text(Context c, Theme t, CharSequence s, float sp, int color) {
        TextView v = new TextView(c);
        v.setText(s);
        v.setTextColor(color);
        v.setTextSize(sp);
        v.setIncludeFontPadding(false);
        v.setTypeface(t.regular());
        return v;
    }

    public static TextView medium(Context c, Theme t, CharSequence s, float sp, int color) {
        TextView v = text(c, t, s, sp, color);
        v.setTypeface(t.medium());
        return v;
    }

    public static TextView mono(Context c, Theme t, CharSequence s, float sp, int color) {
        TextView v = text(c, t, s, sp, color);
        v.setTypeface(t.mono());
        return v;
    }

    /** Screen titles and the wordmark; the typeface comes from the skin. */
    public static TextView display(Context c, Theme t, CharSequence s, float sp, int color) {
        TextView v = text(c, t, s, sp, color);
        v.setTypeface(t.display());
        return v;
    }

    /** Numbers, dates, prices of bytes; serif or mono depending on the skin. */
    public static TextView figure(Context c, Theme t, CharSequence s, float sp, int color) {
        TextView v = text(c, t, s, sp, color);
        v.setTypeface(t.figure());
        return v;
    }

    /**
     * Small caps label above a value ("ROLL", "本次导入"). 印相/仪器 upper-case
     * and space out the latin; Chinese is unaffected by allCaps.
     */
    public static TextView label(Context c, Theme t, CharSequence s, float sp, int color) {
        TextView v = text(c, t, s, sp, color);
        v.setTypeface(t.label());
        if (t.style.caps) {
            v.setAllCaps(true);
            v.setLetterSpacing(0.12f);
        }
        return v;
    }

    /**
     * The A/B/C switcher: a small outlined square in the header of both screens.
     * Deliberately quiet -- the skins are a preference, not a feature of the
     * shooting flow.
     */
    public static TextView styleBadge(Context c, Theme t, String letter) {
        TextView v = mono(c, t, letter, 11f, t.muted);
        v.setGravity(Gravity.CENTER);
        v.setBackground(t.round(0x00000000, t.line, 1f, 9f));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }


    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static View spacer(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    public static View dot(Context c, int color, int sizeDp) {
        View v = new View(c);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        v.setBackground(d);
        return v;
    }

    public static TextView pill(Context c, Theme t, CharSequence s, int bg, int fg) {
        TextView v = text(c, t, s, 10.5f, fg);
        v.setGravity(Gravity.CENTER);
        v.setBackground(t.pill(bg));
        v.setPadding(t.dp(10), t.dp(5), t.dp(10), t.dp(5));
        return v;
    }

    public static ImageView icon(Context c, Theme t, int res, float sizeDp, int tint) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(res);
        iv.setColorFilter(tint);
        iv.setLayoutParams(new LinearLayout.LayoutParams(t.dp(sizeDp), t.dp(sizeDp)));
        return iv;
    }

    public static LinearLayout.LayoutParams lp(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    public static LinearLayout.LayoutParams lp(int width, int height, float weight) {
        return new LinearLayout.LayoutParams(width, height, weight);
    }

    public static LinearLayout.LayoutParams margins(LinearLayout.LayoutParams lp, Theme t,
                                                    float l, float top, float r, float bottom) {
        lp.leftMargin = t.dp(l);
        lp.topMargin = t.dp(top);
        lp.rightMargin = t.dp(r);
        lp.bottomMargin = t.dp(bottom);
        return lp;
    }

    public static void spaceRight(Theme t, View v, float dp) {
        ViewGroup.LayoutParams raw = v.getLayoutParams();
        if (raw instanceof LinearLayout.LayoutParams) {
            ((LinearLayout.LayoutParams) raw).rightMargin = t.dp(dp);
        }
    }

    public static void spaceTop(Theme t, View v, float dp) {
        ViewGroup.LayoutParams raw = v.getLayoutParams();
        if (raw instanceof LinearLayout.LayoutParams) {
            ((LinearLayout.LayoutParams) raw).topMargin = t.dp(dp);
        }
    }

    public static void pad(Theme t, View v, float l, float top, float r, float bottom) {
        v.setPadding(t.dp(l), t.dp(top), t.dp(r), t.dp(bottom));
    }
}
