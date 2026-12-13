package dev.frame.ferry.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

import dev.frame.ferry.BuildConfig;
import dev.frame.ferry.R;
import dev.frame.ferry.core.Phase;
import dev.frame.ferry.data.Shot;

/**
 * 拍摄: status, the frame (live view or the last shot), transfer overlay,
 * telemetry, actions. One screen, one job -- the shell owns fullscreen and tabs.
 */
public final class ShutterScreen extends LinearLayout {

    public interface Listener {
        void onViewfinderToggle();

        void onDrain();

        void onOpenLast();

        void onConnectionToggle();

        void onAbout();

        void onPreviewTap();

        /** The user flipped 保存 JPEG / 保存 RAW; the shell decides whether to accept. */
        void onSavePolicyChanged(boolean jpeg, boolean raw);

        /** The A/B/C badge in the header was tapped. */
        void onStyleRequested();
    }

    private final Theme t;
    private final Listener listener;
    private final boolean wide;

    private final LinearLayout header;
    private LinearLayout wideSide;
    private final View statusDot;
    private final TextView statusText;
    private final TextView chipLive;
    private final TextView chipDevice;

    private final FrameLayout hero;
    private final ImageView preview;
    private final LinearLayout empty;
    private ImageView emptyMarkView;
    private final TextView emptyTitle;
    private final TextView emptySub;

    private final LinearLayout xfer;
    private final TextView xferName;
    private final TextView xferPct;
    private final TextView xferBytes;
    private final TextView xferSpeed;
    private final TrackBar xferBar;

    private final LinearLayout stats;
    private final LinearLayout saveRow;
    private final TextView chipJpeg;
    private final TextView chipRaw;
    private boolean saveJpeg = true;
    private boolean saveRaw = true;
    private final TextView statCount;
    private final TextView statSize;
    private final TextView statSpeed;

    private final TextView primary;
    private final LinearLayout ghosts;
    private final TextView liveButton;
    private final TextView drainButton;
    private final TextView connectionButton;

    private final LinearLayout logToggleRow;
    private final TextView logToggle;
    private final TextView logText;
    private final ScrollView logScroll;
    private final FrameLayout logWrap;

    private boolean chromeVisible = true;
    private boolean hasPreview;
    private boolean logRevealed;
    private boolean logOpen;
    private boolean live;
    private Shot lastShot;

    public ShutterScreen(Context c, Theme t, Listener listener) {
        super(c);
        this.t = t;
        this.listener = listener;
        this.wide = Breakpoints.wide(c);
        setOrientation(VERTICAL);
        setBackgroundColor(t.bg);
        setPadding(t.dp(16), t.dp(10), t.dp(16), t.dp(8));

        // ---- header: brand (tap -> about) + status pill
        header = Widgets.row(c);
        LinearLayout brand = Widgets.row(c);
        brand.setClickable(true);
        brand.setFocusable(true);
        ImageView mark = new ImageView(c);
        mark.setImageResource(R.drawable.brand_mark_small);
        // the mark is ink on paper; every skin recolours it to its own ink
        mark.setColorFilter(t.style.is(Style.Kind.INSTRUMENT) ? t.accent : t.text);
        brand.addView(mark, new LinearLayout.LayoutParams(t.dp(26), t.dp(26)));
        LinearLayout names = Widgets.column(c);
        names.setPadding(t.dp(8), 0, 0, 0);
        TextView word = Widgets.display(c, t, "Frame Ferry", 14f, t.text);
        word.setSingleLine(true);
        word.setLetterSpacing(t.style.monoLabels ? 0.16f : 0.02f);
        TextView sub = Widgets.label(c, t, "A6300  ·  v" + BuildConfig.VERSION_NAME, 7f, t.muted);
        sub.setSingleLine(true);
        sub.setLetterSpacing(0.14f);
        names.addView(word);
        names.addView(sub);
        brand.addView(names);
        brand.setOnClickListener(v -> listener.onAbout());
        // The log drawer is a debugging tool, not a feature: long-press the
        // brand to bring it back (documented in AGENTS.md and the About box).
        brand.setOnLongClickListener(v -> {
            revealLog(!logRevealed);
            return true;
        });
        header.addView(brand);
        header.addView(Widgets.spacer(c));

        LinearLayout pill = Widgets.row(c);
        pill.setBackground(t.style.is(Style.Kind.DARKROOM)
                ? t.pill(t.surface, t.line, 1f)
                : t.round(t.alpha(t.surface, 0.92f), t.line, 1f, 9));
        pill.setPadding(t.dp(10), t.dp(5), t.dp(10), t.dp(5));
        statusDot = Widgets.dot(c, t.muted, 6);
        pill.addView(statusDot, new LinearLayout.LayoutParams(t.dp(6), t.dp(6)));
        statusText = Widgets.label(c, t, Phase.CONNECTING.label, 10.5f, t.muted);
        statusText.setPadding(t.dp(6), 0, 0, 0);
        pill.addView(statusText);
        header.addView(pill);

        TextView styleBadge = Widgets.styleBadge(c, t, t.style.letter);
        styleBadge.setOnClickListener(v -> listener.onStyleRequested());
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                t.dp(28), t.dp(28));
        badgeLp.leftMargin = t.dp(8);
        header.addView(styleBadge, badgeLp);

        // ---- hero: frame + chips + transfer overlay
        hero = new FrameLayout(c);
        int heroEdge = t.style.is(Style.Kind.PAPER) ? t.alpha(t.text, 0.62f)
                : t.style.is(Style.Kind.SKETCH) ? t.alpha(t.text, 0.75f) : t.line;
        hero.setBackground(t.round(t.surface, heroEdge,
                t.style.is(Style.Kind.SKETCH) ? 1.4f : 1f, 26));
        // the preview fills the card, so without an inset it paints over the
        // hairline border the background drawable just drew
        // the sketch border sits ~2 dp inside its bounds (wobble + stroke);
        // inset the content further so the preview cannot paint over it
        int heroInset = Math.max(1, t.dp(t.style.is(Style.Kind.SKETCH) ? 4 : 1));
        hero.setPadding(heroInset, heroInset, heroInset, heroInset);
        hero.setClipToOutline(true);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        heroLp.topMargin = t.dp(14);

        preview = new ImageView(c);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setBackgroundColor(previewBg());
        preview.setOnClickListener(v -> listener.onPreviewTap());
        hero.addView(preview, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = Widgets.column(c);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(t.dp(24), 0, t.dp(24), 0);
        ImageView emptyMark = new ImageView(c);
        emptyMark.setImageResource(R.drawable.brand_mark);
        emptyMark.setAlpha(0.3f);
        emptyMark.setColorFilter(t.style.is(Style.Kind.INSTRUMENT) ? t.accent : t.text);
        empty.addView(emptyMark, new LinearLayout.LayoutParams(t.dp(96), t.dp(79)));
        emptyMarkView = emptyMark;
        emptyTitle = Widgets.display(c, t, "在相机上按快门", 14f, t.text);
        emptyTitle.setGravity(Gravity.CENTER);
        emptyTitle.setPadding(0, t.dp(12), 0, 0);
        empty.addView(emptyTitle);
        emptySub = Widgets.text(c, t, "照片会自动传进来，再交给修图 App", 11f, t.muted);
        emptySub.setGravity(Gravity.CENTER);
        emptySub.setPadding(0, t.dp(6), 0, 0);
        empty.addView(emptySub);
        if (t.style.is(Style.Kind.INSTRUMENT)) {
            // thirds + corner brackets: the frame reads as an instrument panel
            hero.addView(new BracketOverlay(c, t), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        hero.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        chipLive = Widgets.pill(c, t, "取景中", t.alpha(t.surface, 0.85f), t.accent);
        chipLive.setBackground(t.pill(t.alpha(t.surface, 0.85f), t.line, 1f));
        chipLive.setVisibility(GONE);
        FrameLayout.LayoutParams liveLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        liveLp.leftMargin = t.dp(10);
        liveLp.topMargin = t.dp(10);
        hero.addView(chipLive, liveLp);

        chipDevice = Widgets.pill(c, t, "PC REMOTE", t.alpha(t.surface, 0.85f), t.muted);
        chipDevice.setBackground(t.pill(t.alpha(t.surface, 0.85f), t.line, 1f));
        chipDevice.setVisibility(GONE);
        FrameLayout.LayoutParams devLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        devLp.rightMargin = t.dp(10);
        devLp.topMargin = t.dp(10);
        hero.addView(chipDevice, devLp);

        xfer = Widgets.column(c);
        xfer.setBackground(t.round(t.alpha(t.surface, 0.94f), t.line, 1f, 16));
        xfer.setPadding(t.dp(12), t.dp(10), t.dp(12), t.dp(11));
        LinearLayout xferTop = Widgets.row(c);
        xferName = Widgets.mono(c, t, "…", 9.5f, t.text);
        xferName.setSingleLine(true);
        xferName.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        xferTop.addView(xferName, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        xferPct = Widgets.mono(c, t, "0%", 11f, t.accent);
        xferTop.addView(xferPct);
        xfer.addView(xferTop, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        xferBar = new TrackBar(c, t);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, t.dp(t.style.segmented ? 6 : 4));
        barLp.topMargin = t.dp(8);
        xfer.addView(xferBar, barLp);

        LinearLayout xferBottom = Widgets.row(c);
        xferBottom.setPadding(0, t.dp(7), 0, 0);
        xferBytes = Widgets.mono(c, t, "—", 8.5f, t.muted);
        xferSpeed = Widgets.mono(c, t, "—", 8.5f, t.muted);
        xferBottom.addView(xferBytes);
        xferBottom.addView(Widgets.spacer(c));
        xferBottom.addView(xferSpeed);
        xfer.addView(xferBottom, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams xferLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        xferLp.leftMargin = t.dp(10);
        xferLp.rightMargin = t.dp(10);
        xferLp.bottomMargin = t.dp(10);
        hero.addView(xfer, xferLp);
        xfer.setVisibility(GONE);

        // ---- telemetry
        // 仪器 always reads as a telemetry table, even in a narrow column
        stats = (wide || t.style.is(Style.Kind.INSTRUMENT))
                ? Widgets.column(c) : Widgets.row(c);
        LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statsLp.topMargin = t.dp(12);
        statCount = addStat(t.style.statLabels[0]);
        statSize = addStat(t.style.statLabels[1]);
        statSpeed = addStat(t.style.statLabels[2]);

        // ---- what gets kept
        saveRow = Widgets.row(c);
        saveRow.setPadding(0, t.dp(10), 0, 0);
        TextView saveLabel = Widgets.label(c, t, "保存", 9.5f, t.muted);
        saveRow.addView(saveLabel);
        chipJpeg = saveChip("JPEG", true);
        chipRaw = saveChip("RAW", false);
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, t.dp(30));
        chipLp.leftMargin = t.dp(8);
        saveRow.addView(chipJpeg, chipLp);
        LinearLayout.LayoutParams chipLp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, t.dp(30));
        chipLp2.leftMargin = t.dp(6);
        saveRow.addView(chipRaw, chipLp2);
        renderSave();

        // ---- primary action
        primary = Widgets.display(c, t, "在修图 App 中打开", 13f, 0xFFFFFFFF);
        primary.setGravity(Gravity.CENTER);
        if (t.style.monoLabels) primary.setTextSize(11.5f);
        primary.setClickable(true);
        primary.setFocusable(true);
        primary.setOnClickListener(v -> listener.onOpenLast());
        LinearLayout.LayoutParams primaryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, t.dp(48));
        primaryLp.topMargin = t.dp(12);
        setOpenEnabled(false);

        // ---- secondary actions
        ghosts = Widgets.row(c);
        liveButton = ghost("取景", t.text);
        drainButton = ghost("清理", t.muted);
        connectionButton = ghost("连接", t.accent);
        liveButton.setOnClickListener(v -> listener.onViewfinderToggle());
        drainButton.setOnClickListener(v -> listener.onDrain());
        connectionButton.setOnClickListener(v -> listener.onConnectionToggle());
        LinearLayout.LayoutParams g1 = new LinearLayout.LayoutParams(0, t.dp(44), 1f);
        g1.rightMargin = t.dp(6);
        LinearLayout.LayoutParams g2 = new LinearLayout.LayoutParams(0, t.dp(44), 1f);
        g2.rightMargin = t.dp(6);
        LinearLayout.LayoutParams g3 = new LinearLayout.LayoutParams(0, t.dp(44), 1f);
        ghosts.addView(liveButton, g1);
        ghosts.addView(drainButton, g2);
        ghosts.addView(connectionButton, g3);
        LinearLayout.LayoutParams ghostsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ghostsLp.topMargin = t.dp(8);

        // ---- log drawer
        logWrap = new FrameLayout(c);
        logWrap.setBackground(t.round(t.surface, 12));
        logWrap.setVisibility(GONE);
        logScroll = new ScrollView(c);
        logScroll.setVerticalScrollBarEnabled(false);
        logText = Widgets.mono(c, t, "", 9.5f, t.muted);
        logText.setTextIsSelectable(true);
        logText.setPadding(t.dp(10), t.dp(8), t.dp(10), t.dp(8));
        logScroll.addView(logText);
        logWrap.addView(logScroll);

        logToggleRow = Widgets.row(c);
        logToggleRow.setPadding(0, t.dp(10), 0, t.dp(2));
        logToggle = Widgets.text(c, t, "日志 ▾", 10f, t.muted);
        logToggleRow.addView(logToggle);
        logToggleRow.addView(Widgets.spacer(c));
        TextView clear = Widgets.text(c, t, "清空", 9.5f, t.muted);
        clear.setClickable(true);
        clear.setOnClickListener(v -> logText.setText(""));
        logToggleRow.addView(clear);
        TextView hide = Widgets.text(c, t, "隐藏", 9.5f, t.muted);
        hide.setClickable(true);
        hide.setPadding(t.dp(14), 0, 0, 0);
        hide.setOnClickListener(v -> revealLog(false));
        logToggleRow.addView(hide);
        logToggleRow.setOnClickListener(v -> toggleLog());
        logToggleRow.setVisibility(GONE);

        LinearLayout.LayoutParams logLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, t.dp(146));
        logLp.topMargin = t.dp(2);
        logLp.bottomMargin = t.dp(4);

        if (wide) {
            attachWide();
        } else {
            addView(header, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addView(hero, heroLp);
            addView(stats, statsLp);
            addView(saveRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addView(primary, primaryLp);
            addView(ghosts, ghostsLp);
            addView(logToggleRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            addView(logWrap, logLp);
        }
    }

    /**
     * Tablet / wide window: the frame takes the room, the controls move into a
     * fixed side column. Bottom-anchored actions keep the middle from floating.
     */
    private void attachWide() {
        int wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT;
        int match = ViewGroup.LayoutParams.MATCH_PARENT;

        // the frame is big here; a 46 dp mark in the middle of it looks lost
        if (emptyMarkView != null) {
            LinearLayout.LayoutParams markLp =
                    (LinearLayout.LayoutParams) emptyMarkView.getLayoutParams();
            markLp.width = t.dp(124);
            markLp.height = t.dp(102);
            emptyMarkView.setLayoutParams(markLp);
        }
        TextView hint = Widgets.text(getContext(), t,
                "连接相机后，取景与最新一张会出现在这里", 11f, t.alpha(t.muted, 0.85f));
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, t.dp(12), 0, 0);
        empty.addView(hint);

        LinearLayout side = Widgets.column(getContext());
        side.setPadding(t.dp(16), 0, 0, 0);
        wideSide = side;
        side.addView(header, new LinearLayout.LayoutParams(match, wrapContent));
        side.addView(stats, new LinearLayout.LayoutParams(match, wrapContent));
        side.addView(saveRow, new LinearLayout.LayoutParams(match, wrapContent));
        View fill = new View(getContext());
        side.addView(fill, new LinearLayout.LayoutParams(match, 0, 1f));

        View rule = new View(getContext());
        rule.setBackgroundColor(t.line);
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                match, Math.max(1, t.dp(1)));
        ruleLp.topMargin = t.dp(14);
        ruleLp.bottomMargin = t.dp(2);
        side.addView(rule, ruleLp);

        LinearLayout.LayoutParams primaryLp = new LinearLayout.LayoutParams(match, t.dp(48));
        primaryLp.topMargin = t.dp(12);
        side.addView(primary, primaryLp);
        LinearLayout.LayoutParams ghostsLp = new LinearLayout.LayoutParams(match, wrapContent);
        ghostsLp.topMargin = t.dp(8);
        side.addView(ghosts, ghostsLp);
        side.addView(logToggleRow, new LinearLayout.LayoutParams(match, wrapContent));
        LinearLayout.LayoutParams logLp = new LinearLayout.LayoutParams(match, t.dp(146));
        logLp.topMargin = t.dp(2);
        logLp.bottomMargin = t.dp(4);
        side.addView(logWrap, logLp);

        LinearLayout body = Widgets.row(getContext());
        body.addView(hero, new LinearLayout.LayoutParams(0, match, 1f));
        body.addView(side, new LinearLayout.LayoutParams(t.dp(320), match));
        addView(body, new LinearLayout.LayoutParams(match, 0, 1f));
    }

    // ---------------------------------------------------------- rendering

    public void setPhase(Phase phase, String detail) {
        int color;
        switch (phase) {
            case ERROR:
                color = t.err;
                break;
            case CLOSING:
                color = t.warn;
                break;
            case DISCONNECTED:
            case CONNECTING:
                color = t.muted;
                break;
            case IDLE:
                color = t.ok;
                break;
            default:
                color = t.accent;
                break;
        }
        statusText.setText(phase.label);
        statusText.setTextColor(color);
        statusDot.setBackground(oval(color));
        if (phase == Phase.VIEWFINDER) {
            chipLive.setVisibility(VISIBLE);
        } else {
            chipLive.setVisibility(GONE);
        }
        if (phase == Phase.DOWNLOADING) {
            if (detail != null && !detail.isEmpty()) xferName.setText(detail);
        } else if (phase != Phase.CAPTURE) {
            xfer.setVisibility(GONE);
        }
    }

    public void setProgress(long got, long total, double mbps) {
        if (total <= 0) {
            xfer.setVisibility(GONE);
            return;
        }
        xfer.setVisibility(VISIBLE);
        int pct = (int) Math.min(100, got * 100 / Math.max(1, total));
        xferPct.setText(pct + "%");
        xferBar.setFraction(got / (float) total);
        xferBytes.setText(Shot.sizeLabel(got) + "  /  " + Shot.sizeLabel(total));
        xferSpeed.setText(String.format(Locale.US, "%.1f MB/s", mbps));
        if (mbps > 0) statSpeed.setText(String.format(Locale.US, "%.1f MB/s", mbps));
    }

    public void setFrame(Bitmap bmp) {
        if (bmp == null) return;
        preview.setImageBitmap(bmp);
        hasPreview = true;
        empty.setVisibility(GONE);
        if (preview.getAlpha() < 1f) {
            preview.animate().alpha(1f).setDuration(180).start();
        }
    }

    public void setLastShot(Shot shot, Bitmap bmp) {
        lastShot = shot;
        if (shot == null) {
            setOpenEnabled(false);
            statSize.setText("—");
            if (!hasPreview) {
                emptyTitle.setText("在相机上按快门");
                emptySub.setText("照片会自动传进来，再交给修图 App");
                empty.setVisibility(VISIBLE);
            }
            return;
        }
        if (bmp != null) {
            setFrame(bmp);
        } else if (!hasPreview) {
            // RAW has no system thumbnail: still show what just landed
            emptyTitle.setText(shot.format.isRaw() ? "RAW 已导入" : "已导入");
            emptySub.setText(shot.name + "\n" + shot.sizeLabel());
            empty.setVisibility(VISIBLE);
        }
        statSize.setText(shot.sizeLabel());
        setOpenEnabled(true);
    }

    public void setImported(int count) {
        statCount.setText(String.valueOf(count));
    }

    public void setConnected(boolean connected) {
        chipDevice.setVisibility(connected ? VISIBLE : GONE);
        if (!connected) {
            chipLive.setVisibility(GONE);
            live = false;
            setViewfinder(false);
        }
        setConnectionState(connected, null);
    }

    /**
     * The connect button is the one action whose label follows the link state.
     * When an operation is in progress, busyLabel is shown and the button is
     * disabled ("连接中…" / "收尾中…").
     */
    public void setConnectionState(boolean connected, String busyLabel) {
        if (busyLabel != null) {
            connectionButton.setText(busyLabel);
            connectionButton.setTextColor(t.muted);
            connectionButton.setEnabled(false);
            connectionButton.setAlpha(0.6f);
            return;
        }
        connectionButton.setEnabled(true);
        connectionButton.setAlpha(1f);
        connectionButton.setText(connected ? "断开" : "连接");
        connectionButton.setTextColor(connected ? t.err : t.accent);
    }

    public void setViewfinder(boolean on) {
        live = on;
        liveButton.setText(on ? "停止取景" : "取景");
        liveButton.setTextColor(on ? t.accent : t.text);
    }

    public boolean isLive() {
        return live;
    }

    public Shot lastShot() {
        return lastShot;
    }

    public void setChromeVisible(boolean show) {
        chromeVisible = show;
        header.setVisibility(show ? VISIBLE : GONE);
        stats.setVisibility(show ? VISIBLE : GONE);
        primary.setVisibility(show ? VISIBLE : GONE);
        ghosts.setVisibility(show ? VISIBLE : GONE);
        logToggleRow.setVisibility(show && logRevealed ? VISIBLE : GONE);
        logWrap.setVisibility(show && logRevealed && logOpen ? VISIBLE : GONE);
        if (wide && wideSide != null) {
            // the control column is a fixed-width sibling of the frame: keeping it
            // in the layout while hidden left the viewfinder short of fullscreen
            wideSide.setVisibility(show ? VISIBLE : GONE);
        }
        setPadding(show ? t.dp(16) : 0, show ? t.dp(10) : 0,
                show ? t.dp(16) : 0, show ? t.dp(8) : 0);
        if (!wide) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) hero.getLayoutParams();
            lp.topMargin = show ? t.dp(14) : 0;
            hero.setLayoutParams(lp);
        }
        preview.setBackgroundColor(show ? previewBg() : 0xFF000000);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
    }

    public boolean chromeVisible() {
        return chromeVisible;
    }

    public void appendLog(String line) {
        if (logText.length() > 40000) logText.setText("");
        logText.append(line);
        logText.append("\n");
        logScroll.post(() -> logScroll.fullScroll(ScrollView.FOCUS_DOWN));
    }

    private void toggleLog() {
        logOpen = !logOpen;
        logToggle.setText(logOpen ? "日志 ▴" : "日志 ▾");
        logWrap.setVisibility(logOpen ? VISIBLE : GONE);
    }

    /**
     * Show or hide the whole log drawer. Hidden by default: the app is for
     * shooting, the log is for whoever is debugging the USB link. Long-press the
     * brand (or the "隐藏" label once open) toggles it.
     */
    private void revealLog(boolean on) {
        logRevealed = on;
        logOpen = on;
        logToggle.setText(on ? "日志 ▴" : "日志 ▾");
        logToggleRow.setVisibility(on && chromeVisible ? VISIBLE : GONE);
        logWrap.setVisibility(on && chromeVisible ? VISIBLE : GONE);
    }

    private void setOpenEnabled(boolean enabled) {
        primary.setEnabled(enabled);
        primary.setText(enabled ? "在修图 App 中打开" : "还没有照片");
        if (t.style.is(Style.Kind.DARKROOM)) {
            primary.setTextColor(enabled ? 0xFFFFFFFF : t.muted);
            primary.setBackground(enabled
                    ? t.verticalGradient(t.accent, t.accentPressed, 16)
                    : t.round(t.surface2, 16));
        } else if (t.style.is(Style.Kind.PAPER)) {
            // printed sheet: a solid ink block, not a coloured pill
            primary.setTextColor(enabled ? t.onAccent : t.muted);
            primary.setBackground(enabled
                    ? t.round(t.text, 2)
                    : t.round(t.surface2, 2));
        } else if (t.style.is(Style.Kind.SKETCH)) {
            // highlighter block with an ink edge, drawn by hand
            primary.setTextColor(enabled ? t.onAccent : t.muted);
            primary.setBackground(enabled
                    ? t.round(t.accent, t.text, 1.4f, 14)
                    : t.round(t.surface2, 10));
        } else {
            primary.setTextColor(enabled ? t.accent : t.muted);
            primary.setBackground(enabled
                    ? t.round(0x00000000, t.accent, 1f, 2)
                    : t.round(0x00000000, t.line, 1f, 2));
        }
    }

    /** The frame backing: paper for 印相, black for 仪器, surface for 暗房. */
    private int previewBg() {
        return t.style.is(Style.Kind.INSTRUMENT) ? t.bg : t.surface;
    }

    private TextView saveChip(String label, final boolean isJpeg) {
        TextView chip = Widgets.label(getContext(), t, label, 10f, t.muted);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(t.dp(12), 0, t.dp(12), 0);
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setOnClickListener(v -> {
            if (isJpeg) {
                saveJpeg = !saveJpeg;
            } else {
                saveRaw = !saveRaw;
            }
            renderSave();
            listener.onSavePolicyChanged(saveJpeg, saveRaw);
        });
        return chip;
    }

    private void renderSave() {
        styleChip(chipJpeg, saveJpeg);
        styleChip(chipRaw, saveRaw);
    }

    private void styleChip(TextView chip, boolean on) {
        chip.setTextColor(on ? t.accent : t.muted);
        if (t.style.is(Style.Kind.DARKROOM)) {
            chip.setBackground(on
                    ? t.round(t.alpha(t.accent, 0.16f), 9)
                    : t.round(t.surface2, 9));
        } else {
            float radius = t.style.is(Style.Kind.SKETCH) ? 9f : 6f;
            float edge = t.style.is(Style.Kind.SKETCH) ? 1.2f : 1f;
            chip.setBackground(on
                    ? t.round(t.alpha(t.accent, 0.12f), t.accent, edge, radius)
                    : t.round(0x00000000, t.line, edge, radius));
        }
    }

    /** Applied from the shell: initial state and the revert when both would be off. */
    public void setSavePolicy(boolean jpeg, boolean raw) {
        saveJpeg = jpeg;
        saveRaw = raw;
        renderSave();
    }

    private TextView addStat(String label) {
        TextView value = Widgets.figure(getContext(), t, "—",
                t.style.is(Style.Kind.PAPER) ? 15f : 14f, t.text);
        // a narrow 仪器 column still reads better as a telemetry table
        if (wide || t.style.is(Style.Kind.INSTRUMENT)) {
            LinearLayout row = Widgets.row(getContext());
            row.setPadding(0, t.dp(5), 0, t.dp(5));
            row.addView(Widgets.label(getContext(), t, label, 9.5f, t.muted));
            row.addView(Widgets.spacer(getContext()));
            value.setPadding(t.dp(10), 0, 0, 0);
            row.addView(value);
            stats.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return value;
        }
        LinearLayout box = Widgets.column(getContext());
        box.setPadding(0, 0, t.dp(8), 0);
        box.addView(Widgets.label(getContext(), t, label, 8.5f, t.muted));
        value.setPadding(0, t.dp(3), 0, 0);
        box.addView(value);
        stats.addView(box, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return value;
    }

    private TextView ghost(String label, int color) {
        TextView v = Widgets.label(getContext(), t, label, 10.5f, color);
        v.setGravity(Gravity.CENTER);
        v.setBackground(t.style.is(Style.Kind.DARKROOM)
                ? t.round(t.surface, 10)
                : t.round(0x00000000, t.line,
                        t.style.is(Style.Kind.SKETCH) ? 1.2f : 1f,
                        t.style.is(Style.Kind.SKETCH) ? 8f : 3f));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    private GradientDrawable oval(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }
}
