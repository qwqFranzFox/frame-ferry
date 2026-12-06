package dev.a6300.usbprobe;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.HashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * ILCE-6300 USB monitor -- first working phone-side build.
 *
 * This is a literal port of the two things we already proved on the PC:
 *   tools/sdio_probe.py   (open -> claim -> write -> read; nothing else)
 *   tools/lv_stream.py    (handshake + 0x9209 / 0x1008(C002) / 0x1009(C002))
 *
 * IRON LAW (REPORT §38.3): never call UsbDeviceConnection.setInterface() or send
 * SET_CONFIGURATION.  It leaves the camera's PTP endpoints unserviced: commands
 * are ACKed into a two-deep FIFO, then NAKed, and bulk IN stays empty forever.
 * Control transfers keep working, so it looks like a hardware fault.  Unplug and
 * replug the camera to recover.
 */
public class MainActivity extends Activity {

    private static final String TAG = "a6300probe";
    private static final int VID = 0x054C;
    private static final int PID = 0x079C;
    private static final String ACTION_USB_PERMISSION = "dev.a6300.usbprobe.PERMISSION";

    private static final int H_LV = 0xFFFFC002;

    private ImageView preview;
    private TextView tvState, tvDevice, tvCount, tvLast, tvSpeed, tvHint, tvLogToggle;
    private android.view.View dot;
    private android.widget.ProgressBar progress;
    private ViewGroup logWrap;
    private LinearLayout head, statsRow, actionsRow, rootView;
    private android.widget.FrameLayout cardView;
    private boolean fsMode = false;
    private int imported = 0;
    private TextView log;
    private ScrollView logScroll;
    private Button stopBtn, liveBtn, shareBtn, drainBtn;
    private android.net.Uri lastUri;

    private UsbManager usb;
    private UsbDevice cam;
    private final AtomicBoolean started = new AtomicBoolean(false);

    private UsbDeviceConnection conn;
    private UsbInterface iface;
    private UsbEndpoint epIn, epOut, epEvt;

    private int tid = 0;
    private final byte[] rx = new byte[16384];
    private final byte[] carry = new byte[160 * 1024];
    private int carryLen = 0;

    private volatile boolean live = false;
    private volatile boolean liveRequested = false;
    private volatile boolean drainOn = true;   // kept for the handshake path
    private volatile boolean evtRun = false;
    private volatile boolean objReady = false;
    private volatile boolean objReleased = false;
    private volatile boolean busy = false;
    private Thread evtThread;
    private volatile boolean sessionOpen = false;
    private int frames = 0;
    private long fpsT0 = 0;

    private final BroadcastReceiver permReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            if (!ACTION_USB_PERMISSION.equals(intent.getAction())) return;
            boolean granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
            say("broadcast: granted = " + granted);
            if (granted && cam != null) startOnce("broadcast");
        }
    };


    // ------------------------------------------------------------------ UI

    private static final int C_BG      = 0xFF0A0C10;
    private static final int C_CARD    = 0xFF141821;
    private static final int C_CARD2   = 0xFF1D2331;
    private static final int C_ACCENT  = 0xFFFF5A2B;
    private static final int C_TEXT    = 0xFFEDF1F7;
    private static final int C_MUTED   = 0xFF8B94A3;
    private static final int C_OK      = 0xFF35D07F;
    private static final int C_ERR     = 0xFFFF4D4F;

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private android.graphics.drawable.GradientDrawable round(int color, float radiusDp) {
        android.graphics.drawable.GradientDrawable d =
                new android.graphics.drawable.GradientDrawable();
        d.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private android.graphics.drawable.GradientDrawable dotDrawable(int color) {
        android.graphics.drawable.GradientDrawable d =
                new android.graphics.drawable.GradientDrawable();
        d.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(C_BG);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(16), dp(16), dp(16), dp(30));
        getWindow().setStatusBarColor(C_BG);
        getWindow().setNavigationBarColor(C_BG);

        // ---- header
        rootView = root;
        head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        dot = new android.view.View(this);
        dot.setBackground(dotDrawable(C_MUTED));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(9), dp(9));
        dotLp.rightMargin = dp(8);
        head.addView(dot, dotLp);

        tvState = new TextView(this);
        tvState.setText("准备中");
        tvState.setTextColor(C_TEXT);
        tvState.setTextSize(16f);
        head.addView(tvState, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        tvDevice = new TextView(this);
        tvDevice.setText("");
        tvDevice.setTextColor(C_MUTED);
        tvDevice.setTextSize(11f);
        head.addView(tvDevice);
        root.addView(head);

        // ---- preview card
        cardView = new android.widget.FrameLayout(this);
        android.widget.FrameLayout card = (android.widget.FrameLayout) cardView;
        card.setBackground(round(C_CARD, 20));
        card.setClipToOutline(true);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        cardLp.topMargin = dp(14);
        root.addView(card, cardLp);

        preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        preview.setOnClickListener(v -> {
            if (live || liveRequested || fsMode) setFullscreen(!fsMode);
            else shareLast();
        });
        card.addView(preview, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tvHint = new TextView(this);
        tvHint.setText("在相机上按快门，照片会自动出现在这里");
        tvHint.setTextColor(C_MUTED);
        tvHint.setTextSize(13f);
        tvHint.setGravity(Gravity.CENTER);
        tvHint.setPadding(dp(24), 0, dp(24), 0);
        card.addView(tvHint, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        progress = new android.widget.ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setProgress(0);
        progress.setVisibility(android.view.View.GONE);
        android.widget.FrameLayout.LayoutParams prLp = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        prLp.gravity = Gravity.BOTTOM;
        card.addView(progress, prLp);

        // ---- stats
        statsRow = new LinearLayout(this);
        LinearLayout stats = statsRow;
        stats.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statsLp.topMargin = dp(12);
        root.addView(stats, statsLp);

        tvCount = addStat(stats, "本次导入", "0");
        tvLast = addStat(stats, "最近一张", "—");
        tvSpeed = addStat(stats, "速度", "—");

        // ---- actions
        actionsRow = new LinearLayout(this);
        LinearLayout actions = actionsRow;
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = dp(12);
        root.addView(actions, actLp);

        liveBtn = addAction(actions, "取景", C_MUTED);
        liveBtn.setOnClickListener(v -> new Thread(this::startLive).start());
        drainBtn = addAction(actions, "清理", C_MUTED);
        drainBtn.setOnClickListener(v -> new Thread(this::drainNow).start());
        shareBtn = addAction(actions, "打开", C_MUTED);
        shareBtn.setOnClickListener(v -> shareLast());
        stopBtn = addAction(actions, "断开", C_ACCENT);
        ((LinearLayout.LayoutParams) stopBtn.getLayoutParams()).rightMargin = 0;
        stopBtn.setOnClickListener(v -> stopLive());

        setButtons(false);

        // ---- log drawer
        tvLogToggle = new TextView(this);
        tvLogToggle.setText("日志 ▾");
        tvLogToggle.setTextColor(C_MUTED);
        tvLogToggle.setTextSize(12f);
        tvLogToggle.setPadding(0, dp(12), 0, dp(4));
        tvLogToggle.setOnClickListener(v -> toggleLog());
        root.addView(tvLogToggle);

        logWrap = new android.widget.FrameLayout(this);
        logWrap.setBackground(round(C_CARD, 14));
        logWrap.setVisibility(android.view.View.GONE);
        logScroll = new ScrollView(this);
        log = new TextView(this);
        log.setTextSize(10f);
        log.setTextColor(C_MUTED);
        log.setTextIsSelectable(true);
        log.setPadding(dp(12), dp(10), dp(12), dp(10));
        logScroll.addView(log);
        logWrap.addView(logScroll, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams logLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(150));
        logLp.bottomMargin = dp(4);
        root.addView(logWrap, logLp);

        setContentView(root);
        restoreLast();
    }

    /** Bring back the last imported shot after a restart. */
    private void restoreLast() {
        try {
            android.content.SharedPreferences sp =
                    getSharedPreferences("a6300", MODE_PRIVATE);
            imported = sp.getInt("count", 0);
            tvCount.setText(String.valueOf(imported));
            String u = sp.getString("last", null);
            String size = sp.getString("size", null);
            if (size != null) tvLast.setText(size);
            if (u == null) return;
            lastUri = android.net.Uri.parse(u);
            preview.setImageURI(lastUri);
            tvHint.setVisibility(android.view.View.GONE);
            shareBtn.setTextColor(C_ACCENT);
        } catch (Throwable t) {
            say("restoreLast: " + t);
        }
    }

    private TextView addStat(LinearLayout parent, String label, String value) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(C_CARD, 14));
        box.setPadding(dp(12), dp(10), dp(12), dp(10));

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(C_MUTED);
        l.setTextSize(10f);
        box.addView(l);

        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(C_TEXT);
        v.setTextSize(16f);
        v.setPadding(0, dp(3), 0, 0);
        box.addView(v);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = dp(8);
        parent.addView(box, lp);
        return v;
    }

    private Button addAction(LinearLayout parent, String text, int color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(color);
        b.setTextSize(13f);
        b.setAllCaps(false);
        b.setBackground(round(C_CARD2, 14));
        b.setStateListAnimator(null);
        b.setPadding(0, dp(10), 0, dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = dp(8);
        parent.addView(b, lp);
        return b;
    }

    /** Immersive viewfinder: hide everything except the picture. */
    private void setFullscreen(boolean on) {
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            runOnUiThread(() -> setFullscreen(on));
            return;
        }
        if (fsMode == on) return;
        fsMode = on;
        int vis = on ? android.view.View.GONE : android.view.View.VISIBLE;
        head.setVisibility(vis);
        statsRow.setVisibility(vis);
        actionsRow.setVisibility(vis);
        tvLogToggle.setVisibility(vis);
        if (on) logWrap.setVisibility(android.view.View.GONE);
        rootView.setFitsSystemWindows(!on);
        rootView.setPadding(on ? 0 : dp(16), on ? 0 : dp(16),
                on ? 0 : dp(16), on ? 0 : dp(30));
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) cardView.getLayoutParams();
        lp.topMargin = on ? 0 : dp(14);
        cardView.setLayoutParams(lp);
        preview.setBackgroundColor(on ? 0xFF000000 : C_CARD);
        // fullscreen: as large as possible WITHOUT cropping (letterbox the rest)
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int flags = on
                ? (android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                   | android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                   | android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                   | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                   | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                   | android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
                : android.view.View.SYSTEM_UI_FLAG_VISIBLE;
        getWindow().getDecorView().setSystemUiVisibility(flags);
        setRequestedOrientation(on
                ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        say(on ? "fullscreen viewfinder" : "fullscreen off");
    }

    @Override
    public void onBackPressed() {
        if (fsMode) { setFullscreen(false); return; }
        super.onBackPressed();
    }

    private void toggleLog() {
        boolean show = logWrap.getVisibility() != android.view.View.VISIBLE;
        logWrap.setVisibility(show ? android.view.View.VISIBLE : android.view.View.GONE);
        tvLogToggle.setText(show ? "日志 ▴" : "日志 ▾");
    }

    /** Big status line + traffic light. */
    private void setState(String text, int color) {
        runOnUiThread(() -> {
            tvState.setText(text);
            dot.setBackground(dotDrawable(color));
        });
    }

    private void setProgress(int got, int total) {
        runOnUiThread(() -> {
            if (total <= 0) { progress.setVisibility(android.view.View.GONE); return; }
            progress.setVisibility(android.view.View.VISIBLE);
            progress.setProgress((int) (1000L * got / total));
        });
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        buildUi();

        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        usb = (UsbManager) getSystemService(Context.USB_SERVICE);

        Intent pi = new Intent(ACTION_USB_PERMISSION).setPackage(getPackageName());
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
        PendingIntent permIntent = PendingIntent.getBroadcast(this, 0, pi, flags);

        IntentFilter f = new IntentFilter(ACTION_USB_PERMISSION);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(permReceiver, f, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(permReceiver, f);
        }

        say("A6300 USB monitor v35");
        say("android " + Build.VERSION.RELEASE + " / sdk " + Build.VERSION.SDK_INT);

        boolean viaAttach = handleAttach(getIntent());
        new Thread(() -> {
            if (!viaAttach) findAndOpen(permIntent);
        }).start();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleAttach(intent);
    }

    @Override
    protected void onDestroy() {
        live = false;
        try { unregisterReceiver(permReceiver); } catch (Exception ignored) {}
        new Thread(this::finishSession).start();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    private boolean handleAttach(Intent intent) {
        if (intent == null) return false;
        Object o = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
        if (!(o instanceof UsbDevice)) return false;
        UsbDevice d = (UsbDevice) o;
        if (d.getVendorId() != VID || d.getProductId() != PID) return false;
        cam = d;
        say(">>> launched from the USB attach chooser: " + d.getDeviceName());
        say("    hasPermission = " + usb.hasPermission(d));
        startOnce("attach");
        return true;
    }

    // -------------------------------------------------------------- device

    private void findAndOpen(PendingIntent permIntent) {
        HashMap<String, UsbDevice> list = usb.getDeviceList();
        say("usb devices: " + list.size());
        for (UsbDevice d : list.values()) {
            say(String.format("  %04x:%04x  %s", d.getVendorId(), d.getProductId(),
                    d.getProductName()));
            if (d.getVendorId() == VID && d.getProductId() == PID) cam = d;
        }
        if (cam == null) {
            say(">>> camera 054c:079c NOT found (USB Connection = PC Remote?)");
            return;
        }
        if (usb.hasPermission(cam)) {
            say("already permitted");
            startOnce("already");
            return;
        }
        say("asking for permission ...");
        try { usb.requestPermission(cam, permIntent); } catch (Throwable t) { say("req threw: " + t); }
        long deadline = System.currentTimeMillis() + 60_000;
        int i = 0;
        while (System.currentTimeMillis() < deadline) {
            if (usb.hasPermission(cam)) {
                say("permission granted after ~" + (i * 100) + " ms (polled)");
                startOnce("poll");
                return;
            }
            sleep(100);
            i++;
        }
        say(">>> still no permission after 60 s");
    }

    private void startOnce(String how) {
        if (!started.compareAndSet(false, true)) return;
        say("starting live view (" + how + ")");
        UsbDevice d = cam;
        new Thread(() -> run(d)).start();
    }

    private void run(UsbDevice d) {
        try {
            iface = null;
            epIn = epOut = epEvt = null;
            for (int i = 0; i < d.getInterfaceCount(); i++) {
                UsbInterface u = d.getInterface(i);
                for (int j = 0; j < u.getEndpointCount(); j++) {
                    UsbEndpoint e = u.getEndpoint(j);
                    if (e.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                        if ((e.getAddress() & 0x80) != 0) epIn = e; else epOut = e;
                    } else if (e.getType() == UsbConstants.USB_ENDPOINT_XFER_INT
                            && (e.getAddress() & 0x80) != 0) {
                        epEvt = e;
                    }
                }
                if (u.getInterfaceClass() == 6 && iface == null) iface = u;
            }
            if (iface == null || epIn == null || epOut == null) {
                say(">>> no still-image interface / bulk endpoints");
                return;
            }

            // *** exactly what sdio_probe.py does: open -> claim -> talk ***
            conn = usb.openDevice(d);
            if (conn == null) { say(">>> openDevice returned null"); return; }
            boolean ok = conn.claimInterface(iface, false);
            say("claimInterface = " + ok);
            if (!ok) { say(">>> cannot claim"); closeUp(); return; }

            startEventThread();
            if (!openSessionAndHandshake()) return;
            setButtons(true);
            supervisor();
        } catch (Throwable t) {
            say("EXCEPTION: " + Log.getStackTraceString(t));
        } finally {
            finishSession();
        }
    }

    // ------------------------------------------------------------ the loop

    /** OpenSession + the official three-step SDIO handshake (REPORT §28/§37.6). */
    private boolean openSessionAndHandshake() {
        Res r = ptp(0x1002, new int[]{1}, 8000);
        if (r.code == 0x201E) {                       // a killed run left one open
            say("OpenSession -> SessionAlreadyOpen, closing the leftover");
            ptp(0x1003, new int[0], 8000);
            r = ptp(0x1002, new int[]{1}, 8000);
        }
        if (r.code != 0x2001) { say(">>> no session: " + r); return false; }
        sessionOpen = true;
        say("OpenSession(1) ok");

        ptp(0x9201, new int[]{1, 0, 0}, 8000);        // SDIOConnect(1)
        ptp(0x9201, new int[]{2, 0, 0}, 8000);        // SDIOConnect(2)
        ptp(0x9202, new int[]{200}, 8000);            // GetExtDeviceInfo(200)
        ptp(0x9201, new int[]{3, 0, 0}, 8000);        // SDIOConnect(3)
        ptp(0x9202, new int[]{200}, 8000);            // ... twice, on purpose
        say("handshake done");
        return true;
    }

    private void liveViewLoop() {
        for (int k = 0; k < 9; k++) {                 // this is what arms it
            ptp(0x9209, new int[0], 8000);
            sleep(60);
        }
        say("armed; pulling frames");

        live = true;
        frames = 0;
        fpsT0 = System.currentTimeMillis();
        int shown = 0;

        int total = 0;
        int rearmCount = 0;
        loopT0 = System.currentTimeMillis();
        while (live && !objReady) {
            Res poll = ptp(0x9209, new int[0], 8000);   // must interleave every frame
            Res info = ptp(0x1008, new int[]{H_LV}, 8000);
            Res blob = info.code == 0x2001
                    ? ptp(0x1009, new int[]{H_LV}, 15000)
                    : new Res(info.code);
            if (total < 3 || poll.code != 0x2001 || info.code != 0x2001 || blob.code != 0x2001) {
                say(String.format("frame #%d  9209=%s (%dB)  1008=%s (%dB)  1009=%s (%dB)",
                        total, hex4(poll.code), poll.data == null ? 0 : poll.data.length,
                        hex4(info.code), info.data == null ? 0 : info.data.length,
                        hex4(blob.code), blob.data == null ? 0 : blob.data.length));
            }
            if (info.code != 0x2001 || blob.code != 0x2001) {
                curFrame = total;
                say(">>> viewfinder dropped by the camera at frame " + total);
                break;
            }
            total++;
            curFrame = total;
            frames++;
            byte[] jpeg = jpegOf(blob.data);
            if (jpeg != null) {
                Bitmap bmp = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
                if (bmp != null) {
                    shown++;
                    final Bitmap f = bmp;
                    runOnUiThread(() -> preview.setImageBitmap(f));
                }
            }
            long dt = System.currentTimeMillis() - fpsT0;
            if (dt >= 2000) {
                double fps = frames * 1000.0 / dt;
                say(String.format("%.1f fps  %d frames  last frame %d B jpeg",
                        fps, frames, jpeg == null ? 0 : jpeg.length));
                frames = 0;
                fpsT0 = System.currentTimeMillis();
            }
            sleep(35);
        }
        say("loop ended after " + total + " frame(s), shown " + shown);
    }

    /**
     * Live view dies when a device property changes (the user presses AF, the
     * camera re-evaluates exposure, ...).  The camera's own arm sequence is just
     * repeated 0x9209 property polling, so replay that and see if C002 works
     * again.
     */
    private boolean rearm() {
        // The camera suspends live view while it does something else (AF runs,
        // a shot is taken, ...).  First question: does it come back by itself?
        if (waitForLiveView(20_000, "patience")) return true;

        // It does not.  The ObjectInfo for C002 is synthetic (GetObjectInfoEe
        // always answers 2001), so the only real state is the camera's internal
        // GetLiveViewStatus().  A brand new PTP session is the last lever.
        say("   re-arm: new session");
        ptp(0x1003, new int[0], 8000);
        sessionOpen = false;
        sleep(500);
        Res os = ptp(0x1002, new int[]{1}, 8000);
        say("   OpenSession -> " + os);
        if (os.code != 0x2001) return false;
        sessionOpen = true;
        ptp(0x9201, new int[]{1, 0, 0}, 8000);
        ptp(0x9201, new int[]{2, 0, 0}, 8000);
        ptp(0x9202, new int[]{200}, 8000);
        ptp(0x9201, new int[]{3, 0, 0}, 8000);
        ptp(0x9202, new int[]{200}, 8000);
        return waitForLiveView(15_000, "after new session");
    }

    /**
     * Poll 0x9209 and try to read C002 once a second.  Logs how long the camera
     * takes to serve live view again, which is the number we need to know.
     */
    private boolean waitForLiveView(long budgetMs, String label) {
        long t0 = System.currentTimeMillis();
        int tries = 0;
        while (live && System.currentTimeMillis() - t0 < budgetMs) {
            ptp(0x9209, new int[0], 4000);
            tries++;
            Res blob = ptp(0x1009, new int[]{H_LV}, 4000);
            if (blob.code == 0x2001 && blob.data != null) {
                say(String.format("   %s: live view back after %d ms (%d tries)",
                        label, System.currentTimeMillis() - t0, tries));
                return true;
            }
            if (tries == 1 || tries % 5 == 0) {
                say(String.format("   %s: %d ms, 0x1009 -> %s",
                        label, System.currentTimeMillis() - t0, hex4(blob.code)));
            }
            sleep(200);
        }
        return false;
    }

    /** Try one real frame read; tells us whether 0x1009 works again. */
    private boolean probeRead() {
        Res blob = ptp(0x1009, new int[]{H_LV}, 8000);
        boolean ok = blob.code == 0x2001 && blob.data != null;
        say("   probe 0x1009(C002) -> " + blob + (ok ? "  OK" : "  still refused"));
        return ok;
    }

    /** The live-view data container carries a Sony header then the JPEG. */
    private static byte[] jpegOf(byte[] container) {
        int so = indexOf(container, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}, 0);
        if (so < 0) return null;
        int eo = lastIndexOf(container, new byte[]{(byte) 0xFF, (byte) 0xD9});
        if (eo < 0 || eo < so) return null;
        byte[] out = new byte[eo + 2 - so];
        System.arraycopy(container, so, out, 0, out.length);
        return out;
    }

    private static int indexOf(byte[] hay, byte[] needle, int from) {
        outer:
        for (int i = from; i + needle.length <= hay.length; i++) {
            for (int j = 0; j < needle.length; j++) if (hay[i + j] != needle[j]) continue outer;
            return i;
        }
        return -1;
    }

    private static int lastIndexOf(byte[] hay, byte[] needle) {
        outer:
        for (int i = hay.length - needle.length; i >= 0; i--) {
            for (int j = 0; j < needle.length; j++) if (hay[i + j] != needle[j]) continue outer;
            return i;
        }
        return -1;
    }

    private void setButtons(boolean ready) {
        runOnUiThread(() -> {
            liveBtn.setEnabled(ready);
            drainBtn.setEnabled(ready);
            liveBtn.setTextColor(ready ? C_TEXT : C_MUTED);
            drainBtn.setTextColor(ready ? C_TEXT : C_MUTED);
            shareBtn.setTextColor(lastUri != null ? C_ACCENT : C_MUTED);
        });
    }

    /**
     * Ask the camera what is pending on the virtual handle and pull it.  This is
     * the way out of "we missed the ARW and the camera now announces nothing"
     * without pulling the battery (REPORT §33.10).
     */
    private void drainNow() {
        if (busy) { say("busy"); return; }
        busy = true;
        try {
            say("=== DRAIN: pulling whatever is queued on the handle");
            pullCapture();
            say("--- drain done");
        } catch (Throwable t) {
            say("drain: " + Log.getStackTraceString(t));
        } finally {
            busy = false;
        }
    }

    /**
     * Viewfinder and photo pull cannot run at the same time: the pull needs
     * CloseSession -> reopen.  So the supervisor below owns both: a shot
     * announces itself, the viewfinder is asked to stop, the photo is pulled,
     * and the viewfinder is put back exactly as the user left it.
     */
    private void startLive() {
        liveRequested = !liveRequested;
        setFullscreen(liveRequested);
        if (!liveRequested) { live = false; setFullscreen(false); }   // stops the running loop
        setState(liveRequested ? "取景" : "等待拍摄",
                liveRequested ? C_ACCENT : C_OK);
        runOnUiThread(() -> liveBtn.setText(liveRequested ? "停取景" : "取景"));
    }

    /** Blocks forever; owns the camera once the handshake is done. */
    private void supervisor() {
        while (conn != null) {
            try {
                if (objReady) {
                    objReady = false;                   // consume the notification
                    live = false;                       // let the viewfinder unwind
                    int guard = 0;
                    while (busy && guard++ < 200 && conn != null) sleep(20);
                    busy = true;
                    setButtons(false);
                    say("=== 0xC201: a shot is ready");
                    setState("发现新照片", C_ACCENT);
                    pullCapture();
                    busy = false;
                    setButtons(conn != null);
                    say("--- capture complete, waiting for the next shot");
                    if (liveRequested && conn != null) {
                        say("resuming the viewfinder");
                        runLiveOnce();
                    } else {
                        setState("等待拍摄", C_OK);
                        setButtons(conn != null);
                    }
                } else if (liveRequested && !busy && !live && conn != null) {
                    sleep(400);          // don't hammer the camera if it keeps dropping
                    if (liveRequested && !busy && !live) runLiveOnce();
                } else {
                    sleep(50);
                }
            } catch (Throwable t) {
                say("supervisor: " + Log.getStackTraceString(t));
                busy = false;
                sleep(200);
            }
        }
    }

    private void runLiveOnce() {
        if (busy) return;
        busy = true;
        live = true;
        setState("取景", C_ACCENT);
        try {
            liveViewLoop();
        } catch (Throwable t) {
            say("live: " + Log.getStackTraceString(t));
        } finally {
            live = false;
            busy = false;
        }
    }

    // --------------------------------------------------------- main line:
    // shutter -> wait for 0xC201 -> 0x1009 stream, exactly like sdio_whole.py

    /**
     * The main line: the user shoots ON THE CAMERA, the camera pushes 0xC201,
     * we pull.  We never send a shutter command here (AGENTS.md §0).
     */
    private void pullLoop() {
        say(">>> ready. shoot on the camera; this app pulls automatically.");
        while (conn != null) {
            if (busy) { sleep(100); continue; }
            if (!objReady) { sleep(50); continue; }

            busy = true;
            objReady = false;
            try {
                say("=== 0xC201 received");
                setState("发现新照片", C_ACCENT);
                pullCapture();
                say("--- capture complete, waiting for the next shot");
            } catch (Throwable t) {
                say("pull: " + Log.getStackTraceString(t));
            } finally {
                busy = false;
            }
        }
    }

    private static final class ObjectInfo {
        boolean ok;
        int size;
        int format;
        String name = "";

        @Override public String toString() {
            return ok ? String.format("size=%d fmt=0x%04x name=%s", size, format, name)
                      : "no object info";
        }
    }

    /**
     * One capture, copied from tools/sdio_drain.py:
     *   0x1008 -> CloseSession -> settle -> OpenSession + handshake -> 0x1009
     * and repeat for the second object (the ARW of a RAW+JPEG shot).
     */
    private void pullCapture() {
        for (int idx = 1; idx <= 2; idx++) {
            ObjectInfo oi = objectInfo(0xFFFFC001);
            say("  object " + idx + ": " + oi);
            if (!oi.ok || oi.size <= 0) {
                say("  nothing queued on the handle; capture complete");
                break;
            }
            if (!reopenForTransfer(1500)) { say("  reopen failed, stop"); break; }
            if (!downloadObject(0xFFFFC001)) {
                say("  transfer failed; the pipeline may now be blocked");
                break;
            }
        }
    }

    /** CloseSession -> settle -> OpenSession + handshake + GetDeviceInfo. */
    private boolean reopenForTransfer(long settleMs) {
        ptp(0x1003, new int[0], 8000);
        sessionOpen = false;
        say("  settled, reopening the session");
        sleep(settleMs);
        if (!openSessionAndHandshake()) return false;
        ptp(0x1001, new int[0], 8000);            // preflight, like the PC tool
        return true;
    }

    /**
     * Poll 0x1008 until it reports a real object size.  Right after 0xC201 the
     * camera reports size 0 (nothing written yet) and a 0x1009 at that moment
     * burns the object.
     */
    private ObjectInfo waitForObject(int handle, long budgetMs) {
        long t0 = System.currentTimeMillis();
        ObjectInfo oi = objectInfo(handle);
        int tries = 0;
        while (System.currentTimeMillis() - t0 < budgetMs) {
            if (oi.ok && oi.size > 1024) return oi;
            if (tries % 10 == 0) {
                say(String.format("   waiting for the file: %s (+%d ms)",
                        oi, System.currentTimeMillis() - t0));
            }
            sleep(100);
            tries++;
            oi = objectInfo(handle);
        }
        return oi;
    }

    /** 0x1008 ObjectInfo.  Payload starts 12 bytes into the container. */
    private ObjectInfo objectInfo(int handle) {
        ObjectInfo oi = new ObjectInfo();
        Res r = ptp(0x1008, new int[]{handle}, 8000);
        if (r.code != 0x2001 || r.data == null || r.data.length < 12 + 0x34) return oi;
        int p = 12;
        oi.format = u16(r.data, p + 4);
        oi.size = u32(r.data, p + 8);
        int nlen = r.data[p + 0x34] & 0xFF;
        if (nlen > 0 && p + 0x35 + nlen * 2 <= r.data.length) {
            try {
                oi.name = new String(r.data, p + 0x35, nlen * 2, "UTF-16LE");
            } catch (Throwable ignored) {}
        }
        oi.ok = true;
        return oi;
    }

    /** One 0x1009 GetObject(handle), streamed out of the data container. */
    private boolean downloadObject(int handle) {
        say(String.format("--- 0x1009 GetObject(0x%X)", handle));
        carryLen = 0;
        int tid2 = ++tid;
        byte[] cmd = new byte[16];
        putInt(cmd, 0, 16);
        putShort(cmd, 4, 1);
        putShort(cmd, 6, 0x1009);
        putInt(cmd, 8, tid2);
        putInt(cmd, 12, handle);

        long t0 = System.currentTimeMillis();
        int w = conn.bulkTransfer(epOut, cmd, cmd.length, 8000);
        if (w < 0) { say("   command write failed: " + w); setState("相机无响应", C_ERR); return false; }

        int n = conn.bulkTransfer(epIn, rx, rx.length, 8000);
        if (n < 12) { say("   first read: " + n + " bytes"); return false; }
        int length = u32(rx, 0);
        int ctype = u16(rx, 4);
        int rcode = u16(rx, 6);
        say(String.format("   container len=%d type=%d code=0x%04x (first read %d B)",
                length, ctype, rcode, n));
        if (ctype == 3) {
            say("   response only -- no data phase (object gone)");
            return false;
        }
        if (ctype != 2) { say("   unexpected container type"); return false; }

        int total = length - 12;
        setState("正在下载", C_ACCENT);
        setProgress(0, total);
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream(total);
        bos.write(rx, 12, n - 12);
        int got = n - 12;
        byte[] chunk = new byte[2048];
        while (got < total) {
            int want = Math.min(chunk.length, total - got);
            int r = conn.bulkTransfer(epIn, chunk, want, 8000);
            if (r <= 0) { say("   short read at " + got + "/" + total + " (" + r + ")"); break; }
            bos.write(chunk, 0, r);
            got += r;
            setProgress(got, total);
        }
        long dt = System.currentTimeMillis() - t0;
        byte[] blob = bos.toByteArray();
        double mbs = dt > 0 ? (got / 1048576.0) / (dt / 1000.0) : 0;
        say(String.format("   got %d/%d bytes in %d ms (%.1f MB/s)", got, total, dt, mbs));
        final String sp = String.format(java.util.Locale.US, "%.1f MB/s", mbs);
        runOnUiThread(() -> tvSpeed.setText(sp));

        // pull the response container that follows
        int rn = conn.bulkTransfer(epIn, rx, rx.length, 4000);
        if (rn >= 12) {
            say(String.format("   response 0x%04x", u16(rx, 6)));
        }

        boolean jpeg = blob.length > 3 && (blob[0] & 0xFF) == 0xFF
                && (blob[1] & 0xFF) == 0xD8 && (blob[2] & 0xFF) == 0xFF;
        say("   starts with JPEG SOI: " + jpeg);
        if (got <= 0) {
            say("   empty object, nothing to save");
            return false;
        }
        saveToGallery(blob, jpeg);
        return true;
    }

    /**
     * Put the object where other apps can see it.  MediaStore with IS_PENDING is
     * the only way that does not need a storage permission on API 29+.
     */
    private void saveToGallery(byte[] blob, boolean jpeg) {
        String name = "A6300-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",
                java.util.Locale.US).format(new java.util.Date())
                + (jpeg ? ".JPG" : ".ARW");
        try {
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE,
                    jpeg ? "image/jpeg" : "image/x-sony-arw");
            cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_PICTURES + "/A6300");
            cv.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1);
            android.net.Uri uri = getContentResolver().insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) { say("   MediaStore insert returned null"); return; }
            java.io.OutputStream os = getContentResolver().openOutputStream(uri);
            os.write(blob);
            os.close();
            cv.clear();
            cv.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0);
            getContentResolver().update(uri, cv, null, null);
            lastUri = uri;
            say("   saved to gallery: Pictures/A6300/" + name + " (" + blob.length + " B)");
            final int n = ++imported;
            getSharedPreferences("a6300", MODE_PRIVATE).edit()
                    .putString("last", uri.toString())
                    .putString("size", String.format(java.util.Locale.US, "%.1f MB",
                            blob.length / 1048576.0))
                    .putInt("count", n).apply();
            final String sizeTxt = String.format(java.util.Locale.US, "%.1f MB",
                    blob.length / 1048576.0);
            runOnUiThread(() -> {
                tvCount.setText(String.valueOf(n));
                tvLast.setText(sizeTxt);
                progress.setVisibility(android.view.View.GONE);
                tvHint.setVisibility(android.view.View.GONE);
                if (preview.getAlpha() == 0f) preview.animate().alpha(1f).setDuration(220).start();
            });
            setState("等待拍摄", C_OK);
            if (jpeg) {
                final Bitmap bmp = BitmapFactory.decodeByteArray(blob, 0, blob.length);
                if (bmp != null) runOnUiThread(() -> preview.setImageBitmap(bmp));
                runOnUiThread(() -> shareBtn.setEnabled(true));
            }
        } catch (Throwable t) {
            say("   save failed: " + t);
        }
    }

    /** Hand the last shot to whatever app the user picked (CalibRaw, Lightroom, ...). */
    private void shareLast() {
        if (lastUri == null) { say("nothing to share yet"); return; }
        Intent i = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(lastUri, "image/jpeg")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(i, "Open with"));
        } catch (Throwable t) {
            say("no app can open this: " + t);
        }
    }

    private void stopLive() {
        live = false;
        say("stop requested");
        new Thread(this::finishSession).start();
    }

    private synchronized void finishSession() {
        if (conn == null) return;
        if (sessionOpen) {
            sessionOpen = false;
            ptp(0x1003, new int[0], 4000);            // graceful exit: CloseSession only
        }
        closeUp();
    }

    private void closeUp() {
        stopEventThread();
        UsbDeviceConnection c = conn;
        if (c == null) return;
        conn = null;
        try { if (iface != null) c.releaseInterface(iface); } catch (Throwable ignored) {}
        try { c.close(); } catch (Throwable ignored) {}
        say("connection closed");
    }

    // ------------------------------------------------------------ PTP core

    private static final class Res {
        int code;
        byte[] data;
        boolean gotAny;
        int outResult = -1;
        long ms;

        Res(int code) { this.code = code; }

        @Override public String toString() {
            return (gotAny ? String.format("0x%04x", code) : "NO RESPONSE")
                    + " data=" + (data == null ? 0 : data.length) + "B"
                    + " out=" + outResult + " " + ms + "ms";
        }
    }

    private Res ptp(int code, int[] params, int timeoutMs) {
        Res r = new Res(code);
        UsbDeviceConnection c = conn;
        if (c == null) return r;
        try {
            int n = params.length;
            byte[] cmd = new byte[12 + 4 * n];
            putInt(cmd, 0, cmd.length);
            putShort(cmd, 4, 1);
            putShort(cmd, 6, code);
            putInt(cmd, 8, ++tid);
            for (int i = 0; i < n; i++) putInt(cmd, 12 + 4 * i, params[i]);

            long t0 = System.currentTimeMillis();
            carryLen = 0;
            r.outResult = c.bulkTransfer(epOut, cmd, cmd.length, timeoutMs);
            if (r.outResult < 0) { r.ms = System.currentTimeMillis() - t0; return r; }

            long deadline = System.currentTimeMillis() + timeoutMs;
            while (System.currentTimeMillis() < deadline) {
                byte[] cc = readContainer(deadline);
                if (cc == null) break;
                int type = u16(cc, 4);
                if (type == 2) { r.data = cc; r.gotAny = true; continue; }
                if (type == 3) { r.code = u16(cc, 6); r.gotAny = true; break; }
                if (type == 4) { say("   event 0x" + Integer.toHexString(u16(cc, 6))); continue; }
                break;
            }
            r.ms = System.currentTimeMillis() - t0;
        } catch (Throwable t) {
            say("ptp 0x" + Integer.toHexString(code) + ": " + t);
        }
        drainEvents();
        return r;
    }

    private int dbgContainers = 0;
    private volatile int curFrame = 0;
    private volatile long loopT0 = 0;

    private byte[] readContainer(long deadline) {
        while (System.currentTimeMillis() < deadline) {
            if (carryLen >= 4) {
                int len = u32(carry, 0);
                if (len < 4 || len > carry.length) {
                    say("   bad container length " + len + ", dropping carry");
                    carryLen = 0;
                    return null;
                }
                if (carryLen >= len) {
                    if (dbgContainers < 12) {
                        dbgContainers++;
                        say(String.format("     container len=%d type=%d", len, u16(carry, 4)));
                    }
                    byte[] out = new byte[len];
                    System.arraycopy(carry, 0, out, 0, len);
                    carryLen -= len;
                    System.arraycopy(carry, len, carry, 0, carryLen);
                    return out;
                }
            }
            int remain = (int) Math.max(1, deadline - System.currentTimeMillis());
            int n = conn.bulkTransfer(epIn, rx, rx.length, remain);
            if (n < 0) return null;          // timeout / pipe error
            if (n == 0) continue;            // zero-length packet: NOT end of data
            if (carryLen + n > carry.length) {
                say("   carry overflow, dropping");
                carryLen = 0;
                continue;
            }
            System.arraycopy(rx, 0, carry, carryLen, n);
            carryLen += n;
        }
        return null;
    }

    /** Drain EP 0x83 -- leaving it unread makes the camera drop the link. */
    /** Synchronous drain, only used around the handshake. */
    private void drainEvents() {
        if (epEvt == null || conn == null || !drainOn) return;
        byte[] b = new byte[64];
        for (int i = 0; i < 16; i++) {
            int n = conn.bulkTransfer(epEvt, b, b.length, 5);
            if (n <= 0) break;
        }
    }

    /**
     * Dedicated event reader.  The camera stops producing live-view frames if
     * EP 0x83 is not drained, but draining it inline in the frame loop costs
     * ~5 ms per command and the stream dies after a few seconds.  So: one
     * thread blocks on 0x83 forever, the frame loop never touches it.
     */
    private void startEventThread() {
        if (epEvt == null || evtThread != null) return;
        evtRun = true;
        evtThread = new Thread(() -> {
            byte[] b = new byte[64];
            long n0 = 0;
            say("event thread started");
            while (evtRun) {
                UsbDeviceConnection c = conn;
                if (c == null) break;
                int n;
                try {
                    n = c.bulkTransfer(epEvt, b, b.length, 200);
                } catch (Throwable t) {
                    break;
                }
                if (n >= 8) {
                    n0++;
                    int evLen = u32(b, 0);
                    int npar = Math.max(0, Math.min(4, (Math.min(evLen, n) - 12) / 4));
                    StringBuilder sb = new StringBuilder();
                    for (int k = 0; k < npar; k++) sb.append(String.format(" 0x%x", u32(b, 12 + 4 * k)));
                    if (u16(b, 6) == 0xC201) objReady = true;
                    if (u16(b, 6) == 0xC202) objReleased = true;
                    say(String.format("   evt 0x%04x #%d at frame %d (+%d ms)%s",
                            u16(b, 6), n0, curFrame,
                            System.currentTimeMillis() - loopT0, sb));
                }
            }
            say("event thread stopped, " + n0 + " events");
        }, "evt");
        evtThread.setDaemon(true);
        evtThread.start();
    }

    private void stopEventThread() {
        evtRun = false;
        Thread t = evtThread;
        evtThread = null;
        if (t != null) {
            try { t.join(300); } catch (InterruptedException ignored) {}
        }
    }

    // ------------------------------------------------------------- helpers

    private void say(String s) {
        Log.i(TAG, s);
        runOnUiThread(() -> {
            log.append(s + "\n");
            logScroll.post(() -> logScroll.fullScroll(ScrollView.FOCUS_DOWN));
        });
    }

    private static String hex4(int v) {
        return String.format("0x%04x", v);
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }

    private static int u16(byte[] b, int o) {
        return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8);
    }

    private static int u32(byte[] b, int o) {
        return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8)
                | ((b[o + 2] & 0xff) << 16) | ((b[o + 3] & 0xff) << 24);
    }

    private static void putShort(byte[] b, int o, int v) {
        b[o] = (byte) (v & 0xff);
        b[o + 1] = (byte) ((v >> 8) & 0xff);
    }

    private static void putInt(byte[] b, int o, int v) {
        b[o] = (byte) (v & 0xff);
        b[o + 1] = (byte) ((v >> 8) & 0xff);
        b[o + 2] = (byte) ((v >> 16) & 0xff);
        b[o + 3] = (byte) ((v >> 24) & 0xff);
    }
}
