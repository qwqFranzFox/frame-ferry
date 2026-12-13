package dev.a6300.companion.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The A/B/C picker. Each row paints its own palette, so the choice is made by
 * looking at the skin rather than by reading its name.
 */
public final class StylePicker {

    public interface Listener {
        void onStyleSelected(Style style);
    }

    private StylePicker() {
    }

    public static void show(Context c, Theme t, Style current, final Listener listener) {
        final Dialog dialog = new Dialog(c);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        int width = Math.min(c.getResources().getDisplayMetrics().widthPixels - t.dp(44),
                t.dp(420));

        LinearLayout card = Widgets.column(c);
        card.setBackground(t.round(t.surface, 20));
        card.setClipToOutline(true);
        card.setPadding(t.dp(18), t.dp(16), t.dp(18), t.dp(8));

        LinearLayout titleRow = Widgets.row(c);
        titleRow.addView(Widgets.display(c, t, "界面风格", 18f, t.text));
        titleRow.addView(Widgets.spacer(c));
        titleRow.addView(Widgets.mono(c, t, "A – E", 9f, t.muted));
        card.addView(titleRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView note = Widgets.text(c, t,
                "立即生效，下次启动沿用。五套风格共用同一条相机链路。", 9.5f, t.muted);
        note.setPadding(0, t.dp(6), 0, t.dp(12));
        card.addView(note);

        for (Style style : Style.ALL) {
            LinearLayout row = row(c, t, style, style == current, dialog, listener);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = t.dp(6);
            card.addView(row, lp);
        }

        TextView close = Widgets.text(c, t, "关闭", 11f, t.muted);
        close.setGravity(Gravity.END);
        close.setPadding(0, t.dp(6), 0, t.dp(6));
        close.setClickable(true);
        close.setOnClickListener(v -> dialog.dismiss());
        card.addView(close, new LinearLayout.LayoutParams(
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

    private static LinearLayout row(Context c, Theme t, final Style style, boolean current,
                                    final Dialog dialog, final Listener listener) {
        LinearLayout row = Widgets.row(c);
        row.setPadding(t.dp(10), t.dp(10), t.dp(10), t.dp(10));
        row.setBackground(current
                ? t.round(t.alpha(t.accent, 0.12f), t.accent, 1f, 12)
                : t.round(t.surface2, 12));
        row.setClickable(true);
        row.setFocusable(true);

        FrameLayout swatch = new FrameLayout(c);
        swatch.setBackground(t.round(style.bg, style.line, 1f, 4));
        TextView letters = new TextView(c);
        letters.setText("Aa");
        letters.setTextSize(13f);
        letters.setTextColor(style.accent);
        letters.setGravity(Gravity.CENTER);
        letters.setTypeface(style.sketch
                ? android.graphics.Typeface.create("casual", android.graphics.Typeface.BOLD)
                : style.serif
                ? android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD)
                : style.monoLabels
                ? android.graphics.Typeface.create("monospace", android.graphics.Typeface.NORMAL)
                : android.graphics.Typeface.create("sans-serif-medium",
                        android.graphics.Typeface.NORMAL));
        swatch.addView(letters, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        View bar = new View(c);
        bar.setBackgroundColor(style.accent);
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, t.dp(2), Gravity.BOTTOM);
        swatch.addView(bar, barLp);
        row.addView(swatch, new LinearLayout.LayoutParams(t.dp(44), t.dp(44)));

        LinearLayout text = Widgets.column(c);
        text.setPadding(t.dp(12), 0, 0, 0);
        LinearLayout title = Widgets.row(c);
        title.addView(Widgets.mono(c, t, style.letter, 9f, t.muted));
        TextView name = Widgets.display(c, t, style.name, 14f, t.text);
        name.setPadding(t.dp(6), 0, 0, 0);
        title.addView(name);
        text.addView(title);
        TextView note = Widgets.text(c, t, style.note, 9f, t.muted);
        note.setPadding(0, t.dp(3), 0, 0);
        text.addView(note);
        row.addView(text, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView check = Widgets.medium(c, t, current ? "✓" : "", 14f, t.accent);
        row.addView(check);

        row.setOnClickListener(v -> {
            dialog.dismiss();
            if (!current) listener.onStyleSelected(style);
        });
        return row;
    }
}
