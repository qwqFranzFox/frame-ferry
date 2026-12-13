package dev.a6300.companion.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import dev.a6300.companion.R;

/**
 * 拍摄 / 图库. One control, three voices:
 *
 * <ul>
 *   <li>暗房: icon over label, accent when selected (the original bar).</li>
 *   <li>印相: serif words with an underline, like the tabs of a printed index.</li>
 *   <li>仪器: numbered mono tabs ("01 拍摄").</li>
 * </ul>
 *
 * The rail variant (tablet / wide window) is the same tab content stacked in the
 * left column; only the geometry differs.
 */
public final class BottomNav extends LinearLayout {

    public interface Listener {
        void onTabSelected(int index);
    }

    private static final String[] TITLES = {"拍摄", "图库"};
    private static final int[] ICONS = {R.drawable.ic_camera, R.drawable.ic_grid};

    private final Theme theme;
    private final Listener listener;
    private final boolean rail;
    private final Tab[] tabs = new Tab[2];
    private int selected;

    private static final class Tab {
        LinearLayout root;
        ImageView icon;
        TextView label;
        TextView number;
        View indicator;
    }

    public BottomNav(Context c, Theme t, Listener l) {
        this(c, t, l, false);
    }

    public BottomNav(Context c, Theme t, Listener l, boolean rail) {
        super(c);
        this.theme = t;
        this.listener = l;
        this.rail = rail;
        setBackgroundColor(t.bg);
        if (rail) {
            buildRail();
        } else {
            buildBar();
        }
        select(0);
    }

    // ------------------------------------------------------------- bars

    private void buildBar() {
        setOrientation(VERTICAL);
        View rule = new View(getContext());
        rule.setBackgroundColor(theme.line);
        addView(rule, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, theme.dp(1))));

        LinearLayout row = Widgets.row(getContext());
        row.setGravity(Gravity.CENTER);
        int height = theme.style.is(Style.Kind.DARKROOM) ? 56
                : theme.style.is(Style.Kind.PAPER) || theme.style.is(Style.Kind.SKETCH) ? 62 : 50;
        addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, theme.dp(height)));

        for (int i = 0; i < 2; i++) {
            Tab tab = barTab(i);
            tabs[i] = tab;
            row.addView(tab.root, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
    }

    private void buildRail() {
        setOrientation(HORIZONTAL);
        LinearLayout column = Widgets.column(getContext());
        column.setGravity(Gravity.CENTER);
        column.setPadding(0, theme.dp(18), 0, theme.dp(18));
        addView(column, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        View hairline = new View(getContext());
        hairline.setBackgroundColor(theme.line);
        addView(hairline, new LinearLayout.LayoutParams(
                Math.max(1, theme.dp(1)), ViewGroup.LayoutParams.MATCH_PARENT));

        int height = theme.style.is(Style.Kind.DARKROOM) ? 76
                : theme.style.is(Style.Kind.PAPER) || theme.style.is(Style.Kind.SKETCH) ? 68 : 60;
        for (int i = 0; i < 2; i++) {
            Tab tab = railTab(i);
            tabs[i] = tab;
            column.addView(tab.root, new LinearLayout.LayoutParams(
                    theme.dp(84), theme.dp(height)));
        }
    }

    // ------------------------------------------------------------ tabs

    private Tab barTab(int index) {
        Tab tab = new Tab();
        LinearLayout box = Widgets.column(getContext());
        box.setGravity(Gravity.CENTER);
        tab.root = box;
        if (theme.style.is(Style.Kind.DARKROOM)) {
            addIcon(tab, index);
            tab.label = Widgets.text(getContext(), theme, TITLES[index], 9.5f, theme.muted);
            tab.label.setPadding(0, theme.dp(4), 0, 0);
            box.addView(tab.label, wrap());
        } else if (theme.style.is(Style.Kind.PAPER)) {
            tab.label = Widgets.display(getContext(), theme, TITLES[index], 13f, theme.muted);
            box.addView(tab.label, wrap());
            tab.indicator = new View(getContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    theme.dp(38), theme.dp(2));
            lp.topMargin = theme.dp(6);
            box.addView(tab.indicator, lp);
        } else if (theme.style.is(Style.Kind.SKETCH)) {
            tab.label = Widgets.display(getContext(), theme, TITLES[index], 14f, theme.muted);
            box.addView(tab.label, wrap());
            tab.indicator = new SketchRule(getContext(), 0x00000000);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    theme.dp(44), theme.dp(9));
            lp.topMargin = theme.dp(1);
            box.addView(tab.indicator, lp);
        } else {
            tab.number = Widgets.mono(getContext(), theme,
                    String.format("%02d", index + 1), 8.5f, theme.muted);
            tab.label = Widgets.mono(getContext(), theme, TITLES[index], 11f, theme.muted);
            tab.label.setPadding(theme.dp(6), 0, 0, 0);
            LinearLayout line = Widgets.row(getContext());
            line.addView(tab.number);
            line.addView(tab.label);
            box.addView(line, wrap());
        }
        onClick(tab, index);
        return tab;
    }

    private Tab railTab(int index) {
        Tab tab = new Tab();
        LinearLayout box = Widgets.column(getContext());
        box.setGravity(Gravity.CENTER);
        tab.root = box;
        if (theme.style.is(Style.Kind.DARKROOM)) {
            addIcon(tab, index);
            tab.label = Widgets.text(getContext(), theme, TITLES[index], 9.5f, theme.muted);
            tab.label.setPadding(0, theme.dp(4), 0, 0);
            box.addView(tab.label, wrap());
        } else if (theme.style.is(Style.Kind.PAPER)) {
            tab.label = Widgets.display(getContext(), theme, TITLES[index], 13f, theme.muted);
            box.addView(tab.label, wrap());
            tab.indicator = new View(getContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    theme.dp(30), theme.dp(2));
            lp.topMargin = theme.dp(6);
            box.addView(tab.indicator, lp);
        } else if (theme.style.is(Style.Kind.SKETCH)) {
            tab.label = Widgets.display(getContext(), theme, TITLES[index], 14f, theme.muted);
            box.addView(tab.label, wrap());
            tab.indicator = new SketchRule(getContext(), 0x00000000);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    theme.dp(36), theme.dp(9));
            lp.topMargin = theme.dp(1);
            box.addView(tab.indicator, lp);
        } else {
            tab.number = Widgets.mono(getContext(), theme,
                    String.format("%02d", index + 1), 8.5f, theme.muted);
            tab.label = Widgets.mono(getContext(), theme, TITLES[index], 11f, theme.muted);
            tab.label.setPadding(0, theme.dp(3), 0, 0);
            // a vertical LinearLayout defaults children to MATCH_PARENT width,
            // which left-aligned the number instead of centring it
            box.addView(tab.number, wrap());
            box.addView(tab.label, wrap());
        }
        onClick(tab, index);
        return tab;
    }

    private void addIcon(Tab tab, int index) {
        tab.icon = new ImageView(getContext());
        tab.icon.setImageResource(ICONS[index]);
        tab.icon.setLayoutParams(new LinearLayout.LayoutParams(
                theme.dp(19), theme.dp(19)));
        tab.root.addView(tab.icon);
    }

    private void onClick(Tab tab, final int index) {
        tab.root.setClickable(true);
        tab.root.setFocusable(true);
        tab.root.setOnClickListener(v -> {
            select(index);
            if (listener != null) listener.onTabSelected(index);
        });
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public void select(int index) {
        selected = index;
        for (int i = 0; i < 2; i++) {
            Tab tab = tabs[i];
            if (tab == null) continue;
            boolean on = i == index;
            int color = on ? theme.accent : theme.muted;
            if (tab.icon != null) {
                Drawable d = tab.icon.getDrawable();
                if (d != null) {
                    d = d.mutate();
                    d.setTint(color);
                    tab.icon.setImageDrawable(d);
                }
            }
            if (tab.label != null) {
                tab.label.setTextColor(color);
                if (theme.style.is(Style.Kind.DARKROOM)) {
                    tab.label.setTypeface(on ? theme.medium() : theme.regular());
                }
            }
            if (tab.number != null) tab.number.setTextColor(color);
            if (tab.indicator != null) {
                if (tab.indicator instanceof SketchRule) {
                    ((SketchRule) tab.indicator).setColor(on ? theme.accent : 0x00000000);
                } else {
                    tab.indicator.setBackgroundColor(on ? theme.accent : 0x00000000);
                }
            }
        }
    }

    public int selected() {
        return selected;
    }
}
