package dev.frame.ferry;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.drawable.ColorDrawable;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import dev.frame.ferry.core.CameraController;
import dev.frame.ferry.core.Phase;
import dev.frame.ferry.core.ShotFormat;
import dev.frame.ferry.data.SavePolicy;
import dev.frame.ferry.data.Shot;
import dev.frame.ferry.data.ShotStore;
import dev.frame.ferry.ui.BottomNav;
import dev.frame.ferry.ui.Breakpoints;
import dev.frame.ferry.ui.GalleryScreen;
import dev.frame.ferry.ui.ShutterScreen;
import dev.frame.ferry.ui.Style;
import dev.frame.ferry.ui.StylePicker;
import dev.frame.ferry.ui.Theme;

/**
 * The shell: two screens (拍摄 / 图库), the USB permission dance, and fullscreen
 * viewfinder. Everything camera-shaped lives in CameraController; everything
 * MediaStore-shaped lives in ShotStore.
 */
public class MainActivity extends Activity
        implements ShutterScreen.Listener, GalleryScreen.Listener, CameraController.Callback {

    private static final String TAG = "frameferry";
    private static final int VID = 0x054C;
    private static final int PID = 0x079C;
    private static final String ACTION_USB_PERMISSION = "dev.frame.ferry.PERMISSION";
    private static final String PREFS_UI = "ui";
    private static final String PREF_STYLE = "style";

    private Theme theme;
    /** A/B/C: a preference, unlike the save switches, so it survives a restart. */
    private Style style;
    private ShotStore store;
    private ShutterScreen shutter;
    private GalleryScreen gallery;
    private BottomNav nav;
    private LinearLayout root;

    private UsbManager usb;
    private volatile UsbDevice camera;
    private PendingIntent permIntent;
    private CameraController controller;
    private final AtomicBoolean starting = new AtomicBoolean(false);
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private boolean fullscreen;
    private boolean uiWide;
    private int currentTab;
    private int importedCount;
    /** What to keep; deliberately not persisted: every launch starts with both on. */
    private SavePolicy savePolicy = SavePolicy.ALL;
    private Shot lastShot;
    private final ArrayDeque<String> logLines = new ArrayDeque<>();
    private boolean connected;
    private boolean connecting;
    private boolean stopping;
    private boolean pendingConnect;
    private boolean resumeLiveAfterGallery;
    private boolean liveBeforePause;
    private volatile boolean destroyed;
    private Phase lastPhase = Phase.DISCONNECTED;

    private final BroadcastReceiver permReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            if (!ACTION_USB_PERMISSION.equals(intent.getAction())) return;
            boolean granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
            log("broadcast: granted = " + granted);
            if (granted && camera != null && connecting) {
                connect();
            } else {
                connecting = false;
                starting.set(false);
                runOnUiThread(() -> {
                    shutter.setConnectionState(false, null);
                    if (lastPhase != Phase.ERROR) showPhase(Phase.DISCONNECTED);
                });
            }
        }
    };

    private final BroadcastReceiver detachReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            if (!UsbManager.ACTION_USB_DEVICE_DETACHED.equals(intent.getAction())) return;
            UsbDevice gone = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
            if (gone == null || camera == null) return;
            if (!gone.getDeviceName().equals(camera.getDeviceName())) return;
            log(">>> camera detached");
            camera = null;
            connecting = false;
            connected = false;
            shutter.setConnected(false);
            shutter.setViewfinder(false);
            if (controller != null) {
                stopping = true;
                controller.stop();
                showPhase(Phase.CLOSING);
                shutter.setConnectionState(false, "收尾中…");
            } else {
                starting.set(false);
                stopping = false;
                showPhase(Phase.DISCONNECTED);
                shutter.setConnectionState(false, null);
            }
            setFullscreen(false);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SharedPreferences prefs = getSharedPreferences(PREFS_UI, MODE_PRIVATE);
        style = Style.byLetter(prefs.getString(PREF_STYLE, null), Style.DARKROOM);
        theme = new Theme(this, style);
        applyWindowColors();
        store = new ShotStore(this);
        usb = (UsbManager) getSystemService(Context.USB_SERVICE);

        buildUi();
        applyHomeOrientation();

        Intent permission = new Intent(ACTION_USB_PERMISSION).setPackage(getPackageName());
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
        permIntent = PendingIntent.getBroadcast(this, 0, permission, flags);

        IntentFilter permFilter = new IntentFilter(ACTION_USB_PERMISSION);
        IntentFilter detachFilter = new IntentFilter(UsbManager.ACTION_USB_DEVICE_DETACHED);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(permReceiver, permFilter, Context.RECEIVER_EXPORTED);
            registerReceiver(detachReceiver, detachFilter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(permReceiver, permFilter);
            registerReceiver(detachReceiver, detachFilter);
        }

        log("Frame Ferry " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")");
        log("android " + Build.VERSION.RELEASE + " / sdk " + Build.VERSION.SDK_INT);

        boolean viaAttach = handleAttach(getIntent());
        if (!viaAttach) {
            log("启动：未连接。点「连接」或从 USB「打开设备」进入会自动连接");
            showPhase(Phase.DISCONNECTED);
            shutter.setConnectionState(false, null);
        }
        loadLatest();
    }

    private void buildUi() {
        uiWide = Breakpoints.wide(this);

        root = new LinearLayout(this);
        root.setOrientation(uiWide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bg);
        root.setFitsSystemWindows(true);

        FrameLayout content = new FrameLayout(this);
        shutter = new ShutterScreen(this, theme, this);
        gallery = new GalleryScreen(this, theme, store, this);
        gallery.setVisibility(View.GONE);
        content.addView(shutter, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.addView(gallery, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (uiWide) {
            // rail on the left, panes on the right; the two-pane shutter screen
            // lives inside `content`
            nav = new BottomNav(this, theme, this::showTab, true);
            root.addView(nav, new LinearLayout.LayoutParams(
                    theme.dp(92), ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(content, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        } else {
            nav = new BottomNav(this, theme, this::showTab);
            root.addView(content, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            root.addView(nav, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        setContentView(root);
        shutter.setSavePolicy(savePolicy.jpeg, savePolicy.raw);
        showPhase(Phase.DISCONNECTED);
        shutter.setConnectionState(false, null);
    }

    /**
     * Phones are portrait-only (the layout says so). Tablets follow the user's
     * rotation preference, lock included -- USER, not FULL_SENSOR: a tablet
     * lying flat on a desk must not ignore a portrait lock.
     */
    private void applyHomeOrientation() {
        setRequestedOrientation(Breakpoints.tablet(this)
                ? ActivityInfo.SCREEN_ORIENTATION_USER
                : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    }

    /**
     * The layout family changed (tablet rotated into/out of a narrow window).
     * The camera lives in this activity, so only the views are rebuilt: the
     * session keeps running, and the screens are re-filled from our own state.
     */
    private void rebuildUi() {
        int tab = currentTab;
        buildUi();
        restoreUi(tab);
        applyFullscreen();
        if (lastShot != null) loadLatest();
    }

    private void restoreUi(int tab) {
        shutter.setPhase(lastPhase, null);
        shutter.setConnected(connected);
        if (stopping) {
            shutter.setConnectionState(connected, "收尾中…");
        } else if (connecting) {
            shutter.setConnectionState(false, "连接中…");
        } else {
            shutter.setConnectionState(connected, null);
        }
        shutter.setImported(importedCount);
        shutter.setSavePolicy(savePolicy.jpeg, savePolicy.raw);
        if (lastShot != null) shutter.setLastShot(lastShot, null);
        if (controller != null) shutter.setViewfinder(controller.isViewfinderWanted());
        for (String line : logLines) shutter.appendLog(line);

        currentTab = tab;
        nav.select(tab);
        shutter.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        gallery.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        if (tab == 1) gallery.refresh();
    }

    private void showTab(int index) {
        currentTab = index;
        nav.select(index);
        shutter.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        gallery.setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        if (index == 1) {
            // browsing the album pauses live view, and only the album gets the bandwidth
            if (controller != null && controller.isViewfinderWanted()) {
                resumeLiveAfterGallery = true;
                controller.requestViewfinder(false);
                shutter.setViewfinder(false);
                setFullscreen(false);
            }
            gallery.refresh();
        } else if (resumeLiveAfterGallery) {
            resumeLiveAfterGallery = false;
            if (controller != null && !stopping) {
                controller.requestViewfinder(true);
                shutter.setViewfinder(true);
                setFullscreen(true);
            }
        }
    }

    // ------------------------------------------------------------ usb flow

    @SuppressWarnings("deprecation")
    private boolean handleAttach(Intent intent) {
        if (intent == null) return false;
        Object extra = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
        if (!(extra instanceof UsbDevice)) return false;
        UsbDevice device = (UsbDevice) extra;
        if (device.getVendorId() != VID || device.getProductId() != PID) return false;
        camera = device;
        log(">>> opened via the USB attach chooser: " + device.getDeviceName());
        if (stopping) {
            pendingConnect = true;
            connecting = true;
            showPhase(Phase.CLOSING);
            shutter.setConnectionState(false, "收尾中…");
            log("还在收尾，关闭完成后自动连接");
            return true;
        }
        if (controller != null || connected) {
            log("already connected; ignoring the attach intent");
            return true;
        }
        connecting = true;
        showPhase(Phase.CONNECTING);
        shutter.setConnectionState(false, "连接中…");
        if (usb.hasPermission(device)) {
            connect();
        } else {
            requestPermission();
        }
        return true;
    }

    /** Only reached after the user taps 连接 or after the USB attach intent. */
    private void scanAndOpen() {
        if (destroyed || !connecting) return;
        HashMap<String, UsbDevice> list = usb.getDeviceList();
        log("usb devices: " + list.size());
        UsbDevice found = null;
        for (UsbDevice d : list.values()) {
            log(String.format(Locale.US, "  %04x:%04x  %s",
                    d.getVendorId(), d.getProductId(), d.getProductName()));
            if (d.getVendorId() == VID && d.getProductId() == PID) found = d;
        }
        if (list.isEmpty()) {
            log(">>> no USB device at all (camera off? USB mode not re-enumerated?)");
            failConnect("没有发现 USB 设备：相机是否开机？改过 USB 模式后请关机重启");
            return;
        }
        if (found == null) {
            log(">>> camera 054c:079c NOT found among " + list.size() + " device(s)");
            failConnect("发现 USB 设备，但不是 PC Remote 模式");
            return;
        }
        camera = found;
        if (usb.hasPermission(camera)) {
            connect();
            return;
        }
        log("asking for permission ...");
        requestPermission();
        long deadline = System.currentTimeMillis() + 60_000;
        while (System.currentTimeMillis() < deadline && !destroyed && connecting) {
            if (usb.hasPermission(camera)) {
                connect();
                return;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                return;
            }
        }
        if (connecting) {
            log(">>> still no permission after 60 s");
            failConnect("没有拿到 USB 权限");
        }
    }

    private void requestPermission() {
        if (camera == null) return;
        try {
            usb.requestPermission(camera, permIntent);
        } catch (Throwable t) {
            log("requestPermission threw: " + t);
        }
    }

    private void connect() {
        if (destroyed || camera == null || !usb.hasPermission(camera)) return;
        if (stopping) {
            pendingConnect = true;
            connecting = true;
            log("相机还在收尾，关闭完成后自动连接");
            return;
        }
        if (controller != null) return;
        if (!starting.compareAndSet(false, true)) return;
        connecting = true;
        log("connecting to " + camera.getDeviceName());
        runOnUiThread(() -> {
            showPhase(Phase.CONNECTING);
            shutter.setConnectionState(false, "连接中…");
        });
        controller = new CameraController(usb, camera, store, this);
        controller.setSavePolicy(savePolicy);
        controller.start();
    }

    private void beginUserConnect() {
        if (destroyed || connecting || stopping || controller != null) return;
        connecting = true;
        log("用户请求连接");
        showPhase(Phase.CONNECTING);
        shutter.setConnectionState(false, "连接中…");
        new Thread(this::scanAndOpen, "frameferry-usb").start();
    }

    private void failConnect(String message) {
        connecting = false;
        starting.set(false);
        log(">>> " + message);
        runOnUiThread(() -> {
            if (controller == null) {
                shutter.setConnectionState(false, null);
                if (lastPhase != Phase.ERROR) showPhase(Phase.DISCONNECTED);
            }
            toast(message);
        });
    }

    private void loadLatest() {
        ioExecute(() -> {
            List<Shot> all = store.recent();
            if (all.isEmpty()) return;
            Shot latest = all.get(0);
            lastShot = latest;
            Shot preview = null;
            for (Shot s : all) {
                if (s.format == ShotFormat.JPEG) {
                    preview = s;
                    break;
                }
            }
            Bitmap bmp = preview == null ? null : store.preview(preview, 1200);
            runOnUiThread(() -> shutter.setLastShot(latest, bmp));
        });
    }

    // -------------------------------------------------------- screen events

    @Override
    public void onViewfinderToggle() {
        if (controller == null) {
            toast("相机未连接");
            return;
        }
        boolean on = !controller.isViewfinderWanted();
        controller.requestViewfinder(on);
        shutter.setViewfinder(on);
        setFullscreen(on);
    }

    @Override
    public void onDrain() {
        if (controller == null) {
            toast("相机未连接");
            return;
        }
        controller.requestDrain();
    }

    @Override
    public void onOpenLast() {
        Shot shot = shutter.lastShot();
        if (shot != null) openShot(shot);
    }

    @Override
    public void onConnectionToggle() {
        if (connected) {
            disconnect();
        } else if (!connecting && !stopping && controller == null) {
            beginUserConnect();
        }
    }

    private void disconnect() {
        if (controller != null) {
            boolean transferring = controller.isTransferring();
            stopping = true;
            controller.stop();
            shutter.setViewfinder(false);
            showPhase(Phase.CLOSING);
            shutter.setConnectionState(true, "收尾中…");
            toast(transferring
                    ? "正在收尾：会先完成当前传输，再关闭会话"
                    : "正在断开…");
        } else {
            showPhase(Phase.DISCONNECTED);
            shutter.setConnectionState(false, null);
        }
        setFullscreen(false);
    }

    @Override
    public void onAbout() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.about_title)
                .setMessage(getString(R.string.about_version,
                        BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
                        + "\n\n" + getString(R.string.about_body))
                .setPositiveButton(R.string.about_ok, null)
                .show();
    }

    @Override
    public void onSavePolicyChanged(boolean jpeg, boolean raw) {
        if (!jpeg && !raw) {
            // keeping nothing is almost never what a shooter means: refuse it
            shutter.setSavePolicy(savePolicy.jpeg, savePolicy.raw);
            toast("至少保存一种格式");
            return;
        }
        savePolicy = new SavePolicy(jpeg, raw);
        if (controller != null) controller.setSavePolicy(savePolicy);
        log("保存设置: " + savePolicy);
    }

    @Override
    public void onStyleRequested() {
        StylePicker.show(this, theme, style, this::applyStyle);
    }

    /**
     * Swap the skin in place: new tokens, rebuilt views, same camera session.
     * The activity is not recreated on purpose -- that would tear down the USB
     * session just because the user tried a different look.
     */
    private void applyStyle(Style next) {
        if (next == null || next == style) return;
        style = next;
        getSharedPreferences(PREFS_UI, MODE_PRIVATE).edit()
                .putString(PREF_STYLE, style.letter).apply();
        theme = new Theme(this, style);
        applyWindowColors();
        log("界面风格: " + style.letter + " · " + style.name);
        rebuildUi();
    }

    /** Window chrome behind the (edge-to-edge-ish) content: bars follow the skin. */
    private void applyWindowColors() {
        getWindow().setBackgroundDrawable(new ColorDrawable(theme.bg));
        getWindow().setStatusBarColor(theme.bg);
        getWindow().setNavigationBarColor(theme.bg);
        if (!fullscreen) {
            getWindow().getDecorView().setSystemUiVisibility(theme.light()
                    ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    : View.SYSTEM_UI_FLAG_VISIBLE);
        }
    }

    @Override
    public void onPreviewTap() {
        if (fullscreen) {
            setFullscreen(false);
            return;
        }
        if (controller != null && controller.isViewfinderWanted()) {
            setFullscreen(true);
            return;
        }
        Shot shot = shutter.lastShot();
        if (shot != null) openShot(shot);
    }

    @Override
    public void onOpenShot(Shot shot) {
        openShot(shot);
    }

    private void openShot(Shot shot) {
        try {
            startActivity(Intent.createChooser(store.openIntent(shot), "打开方式"));
        } catch (Throwable t) {
            toast("没有 App 能打开 " + shot.format.extension);
        }
    }

    // ------------------------------------------------------- camera events

    @Override
    public void onPhase(Phase phase, String detail) {
        lastPhase = phase;
        shutter.setPhase(phase, detail);
        if (phase == Phase.ERROR && fullscreen) setFullscreen(false);
    }

    @Override
    public void onProgress(long got, long total, double mbps) {
        shutter.setProgress(got, total, mbps);
    }

    @Override
    public void onFrame(Bitmap bmp) {
        shutter.setFrame(bmp);
    }

    @Override
    public void onShot(Shot shot, int sessionCount) {
        importedCount = sessionCount;
        lastShot = shot;
        shutter.setImported(sessionCount);
        shutter.setLastShot(shot, null);
        if (shot.format == ShotFormat.JPEG) {
            ioExecute(() -> {
                Bitmap bmp = store.preview(shot, 1200);
                if (bmp != null) runOnUiThread(() -> shutter.setFrame(bmp));
            });
        }
        if (nav.selected() == 1) gallery.refresh();
    }

    @Override
    public void onLog(String line) {
        shutter.appendLog(line);
    }

    @Override
    public void onConnected(boolean isConnected) {
        connected = isConnected;
        shutter.setConnected(isConnected);
        if (isConnected) {
            connecting = false;
            stopping = false;
            shutter.setImported(0);
            return;
        }
        // the worker has finished closing; only now is it safe to allow a new one
        connecting = false;
        stopping = false;
        starting.set(false);
        controller = null;
        if (fullscreen) setFullscreen(false);
        if (lastPhase != Phase.ERROR) {
            showPhase(Phase.DISCONNECTED);
        }
        if (pendingConnect && !destroyed && camera != null) {
            pendingConnect = false;
            connect();
        }
    }

    // ----------------------------------------------------------- fullscreen

    private void setFullscreen(boolean on) {
        if (fullscreen == on) return;
        fullscreen = on;
        applyFullscreen();
    }

    private void applyFullscreen() {
        boolean on = fullscreen;
        shutter.setChromeVisible(!on);
        nav.setVisibility(on ? View.GONE : View.VISIBLE);
        root.setFitsSystemWindows(!on);
        int flags = on
                ? (View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
                : (theme.light()
                ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                : View.SYSTEM_UI_FLAG_VISIBLE);
        getWindow().getDecorView().setSystemUiVisibility(flags);
        setRequestedOrientation(on
                ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : (Breakpoints.tablet(this)
                        ? ActivityInfo.SCREEN_ORIENTATION_USER
                        : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));
        if (on) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    @Override
    public void onBackPressed() {
        if (fullscreen) {
            setFullscreen(false);
            return;
        }
        if (nav.selected() == 1) {
            showTab(0);
            return;
        }
        if (controller != null) {
            stopping = true;
            controller.stop();
        }
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (controller != null && controller.isViewfinderWanted()) {
            liveBeforePause = true;
            controller.requestViewfinder(false);
            shutter.setViewfinder(false);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (liveBeforePause) {
            liveBeforePause = false;
            if (controller != null) {
                controller.requestViewfinder(true);
                shutter.setViewfinder(true);
            }
        }
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        // Phone rotation is off; this only fires on tablets (rotate, split-screen)
        // and while entering/leaving the landscape viewfinder.
        if (Breakpoints.wide(this) != uiWide && !fullscreen) {
            rebuildUi();
            return;
        }
        if (currentTab == 1) gallery.refresh();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (destroyed) return;
        setIntent(intent);
        // Only the USB attach intent auto-connects; coming back from the
        // launcher (or an editor) must not open the camera behind the user's back.
        if (!handleAttach(intent)) {
            log("onNewIntent: no USB device attached, keeping the current state");
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (controller != null) {
            controller.stop();
            controller = null;
        }
        try {
            unregisterReceiver(permReceiver);
        } catch (Throwable ignored) {
        }
        try {
            unregisterReceiver(detachReceiver);
        } catch (Throwable ignored) {
        }
        io.shutdownNow();
        super.onDestroy();
    }

    // -------------------------------------------------------------- helpers

    private void showPhase(Phase phase) {
        lastPhase = phase;
        if (shutter != null) shutter.setPhase(phase, null);
    }

    private void uiPhase(Phase phase, String detail) {
        runOnUiThread(() -> shutter.setPhase(phase, detail));
    }

    private void log(String line) {
        Log.i(TAG, line);
        runOnUiThread(() -> {
            if (shutter != null) shutter.appendLog(line);
            // keep a bounded copy so a rebuilt screen can replay it
            logLines.addLast(line);
            while (logLines.size() > 300) logLines.removeFirst();
        });
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void ioExecute(Runnable task) {
        try {
            io.execute(task);
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // the activity is going away; nothing to refresh
        }
    }
}
