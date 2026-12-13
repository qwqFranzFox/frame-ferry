package dev.frame.ferry.core;

import android.graphics.Bitmap;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import dev.frame.ferry.data.SavePolicy;
import dev.frame.ferry.data.Shot;
import dev.frame.ferry.data.ShotStore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;

/**
 * The single owner of the camera link: opens the device, runs the event stream,
 * decides when to pull, when to show live view, and when to close.
 *
 * Threading contract: one worker thread touches USB and session state. The UI
 * only posts requests (viewfinder on/off, drain, stop); every callback is
 * delivered on the main thread. In particular stop() never closes the device
 * mid-transfer: the loop finishes the object in flight, then closes.
 */
public final class CameraController implements Runnable {

    private static final String TAG = "frameferry";

    /**
     * The camera is a single process-wide resource: at most one PTP worker may
     * touch it. This also covers an Activity recreation overlapping the old
     * worker's graceful close.
     */
    private static final java.util.concurrent.atomic.AtomicBoolean ACTIVE =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    public interface Callback {
        void onPhase(Phase phase, String detail);

        void onProgress(long got, long total, double mbps);

        void onFrame(Bitmap bmp);

        void onShot(Shot shot, int sessionCount);

        void onLog(String line);

        void onConnected(boolean connected);
    }

    private final UsbManager usb;
    private final UsbDevice device;
    private final ShotStore store;
    private final Callback cb;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Object lock = new Object();

    private volatile boolean shutdown;
    private volatile SavePolicy savePolicy = SavePolicy.ALL;
    private volatile boolean viewfinderWanted;
    private volatile boolean objectAdded;
    private volatile boolean drainRequested;
    private volatile boolean transferring;
    private volatile PtTransport transport;

    private UsbDeviceConnection conn;
    private UsbInterface iface;
    private UsbEndpoint epIn;
    private UsbEndpoint epOut;
    private UsbEndpoint epEvt;
    private PtSession session;
    private EventStream events;
    private LiveView liveView;
    private Thread thread;
    private boolean liveRunning;
    private int sessionCount;
    private long progressAt;
    private long transferT0;

    public CameraController(UsbManager usb, UsbDevice device, ShotStore store, Callback cb) {
        this.usb = usb;
        this.device = device;
        this.store = store;
        this.cb = cb;
    }

    public void start() {
        if (thread != null) return;
        thread = new Thread(this, "frameferry-camera");
        thread.start();
    }

    /** Graceful shutdown: the loop closes the session when it is safe to. */
    public void stop() {
        shutdown = true;
        viewfinderWanted = false;
        wake();
    }

    /** True only while an object is actually being read off the camera. */
    public boolean isTransferring() {
        return transferring;
    }

    public void requestViewfinder(boolean on) {
        if (shutdown) return;
        viewfinderWanted = on;
        log(on ? "取景开" : "取景关");
        wake();
    }

    /** Pull whatever is queued on the handle without waiting for an event. */
    /** Used by the two save switches; read per object, so it can change mid-session. */
    public void setSavePolicy(SavePolicy policy) {
        savePolicy = policy == null ? SavePolicy.ALL : policy;
    }

    public void requestDrain() {
        PtTransport t = transport;
        if (t == null || !t.isOpen()) {
            log("尚未连接相机");
            return;
        }
        drainRequested = true;
        wake();
    }

    public boolean isViewfinderWanted() {
        return viewfinderWanted;
    }

    // ------------------------------------------------------------- worker

    @Override
    public void run() {
        phase(Phase.CONNECTING, null);
        long deadline = System.currentTimeMillis() + 6000;
        while (!ACTIVE.compareAndSet(false, true)) {
            if (System.currentTimeMillis() > deadline) {
                log(">>> another camera worker is still closing; giving up");
                phase(Phase.ERROR, "相机忙");
                connected(false);
                return;
            }
            Pause.ms(100);
        }
        if (shutdown) {
            ACTIVE.set(false);
            connected(false);
            return;
        }
        try {
            if (!openUsb()) {
                return;
            }
            transport = new PtTransport(conn, iface, epIn, epOut, this::log);
            session = new PtSession(transport, this::log);
            events = new EventStream(conn, epEvt, this::log, (code, params) -> {
                if (code == Protocol.EVENT_OBJECT_ADDED) {
                    objectAdded = true;
                    log("=== 0xC201: a shot is ready");
                    wake();
                } else if (code == Protocol.EVENT_OBJECT_RELEASED) {
                    log("--- 0xC202: object released");
                }
            });
            events.start();

            if (!session.open()) {
                phase(Phase.ERROR, "打开会话失败");
                return;
            }
            liveView = new LiveView(transport, this::log, new LiveView.Frames() {
                @Override
                public void onFrame(Bitmap bmp) {
                    post(() -> cb.onFrame(bmp));
                }

                @Override
                public void onFps(double fps, int frames) {
                    log(String.format(Locale.US, "%.1f fps  %d frames", fps, frames));
                }
            }, this::liveWanted, this::shotPending);

            connected(true);
            phase(Phase.IDLE, null);
            loop();
            log("stop requested, closing");
        } catch (Throwable t) {
            log("EXCEPTION: " + Log.getStackTraceString(t));
            phase(Phase.ERROR, "内部错误");
        } finally {
            if (session != null) session.closeQuietly();
            if (events != null) events.stop();
            if (transport != null) transport.close();
            ACTIVE.set(false);
            connected(false);
        }
    }

    private void loop() {
        while (!shutdown) {
            if (objectAdded) {
                objectAdded = false;
                pull();
                continue;
            }
            if (drainRequested) {
                drainRequested = false;
                log("=== DRAIN: pulling whatever is queued on the handle");
                pull();
                log("--- drain done");
                continue;
            }
            if (viewfinderWanted && !liveRunning) {
                runLive();
                continue;
            }
            synchronized (lock) {
                try {
                    lock.wait(60);
                } catch (InterruptedException ignored) {
                    // flag-driven; an interrupt is not a state
                }
            }
        }
    }

    private boolean liveWanted() {
        return viewfinderWanted && !shutdown;
    }

    private boolean shotPending() {
        return objectAdded;
    }

    private void runLive() {
        liveRunning = true;
        phase(Phase.VIEWFINDER, null);
        try {
            liveView.run();
        } catch (Throwable t) {
            log("live: " + Log.getStackTraceString(t));
        } finally {
            liveRunning = false;
        }
        if (!shutdown && !objectAdded) {
            phase(Phase.IDLE, null);
            Pause.ms(400);          // don't hammer a camera that keeps dropping it
        }
    }

    /**
     * One capture: 0x1008 -> CloseSession -> settle -> reopen -> 0x1009, twice
     * at most (a RAW+JPEG shot queues two objects on the same handle). The ARW
     * never announces itself, so the second 0x1008 is the only way to find it.
     */
    private void pull() {
        // Covers 0x1008 + reopen + 0x1009: from the user's point of view the
        // current shot is still being finished, even before bytes start moving.
        transferring = true;
        try {
            pullObjects();
        } finally {
            transferring = false;
        }
    }

    private void pullObjects() {
        phase(Phase.CAPTURE, "发现新照片");
        long takenAt = System.currentTimeMillis();
        boolean timeResolved = false;
        for (int idx = 0; idx < 2; idx++) {
            ObjectInfo info = session.info(Protocol.HANDLE_PHOTO);
            log("  object " + (idx + 1) + ": " + info);
            if (!info.ok || info.size <= 0) {
                if (idx == 0) log("  nothing queued on the handle");
                break;
            }
            if (!session.reopenForTransfer(1500)) {
                log("  reopen failed, stop");
                break;
            }

            ByteArrayOutputStream bos =
                    new ByteArrayOutputStream(Math.max(4096, info.size + 64));
            phase(Phase.DOWNLOADING, info.name);
            progressAt = 0;
            transferT0 = System.currentTimeMillis();
            PtTransport.ObjectResult result = transport.getObject(
                    Protocol.HANDLE_PHOTO, bos::write, this::onProgress);
            if (!result.complete) {
                log("  transfer incomplete (" + result.got + "/" + result.total
                        + "); object lost, keeping the camera state clean");
                progress(0, 0, 0);
                phase(Phase.IDLE, null);
                return;
            }
            progress(0, 0, 0);

            byte[] bytes = bos.toByteArray();
            ShotFormat format = PtCodec.sniff(bytes);
            if (!timeResolved) {
                takenAt = ShotStore.takenAtOf(bytes, takenAt);
                timeResolved = true;
            }
            log("   format = " + format);
            if (!savePolicy.allows(format)) {
                // the object is already consumed (one 0x1009 per object); this is
                // the only place "don't keep RAW" can happen without wedging it
                log("   discarded: 保存设置里关掉了 " + format.extension
                        + "（对象已读取并释放）");
                continue;
            }
            try {
                Shot shot = store.save(bytes, takenAt);
                sessionCount++;
                log("   saved to gallery: " + shot.name + " (" + shot.sizeLabel() + ")");
                final int count = sessionCount;
                post(() -> cb.onShot(shot, count));
            } catch (Throwable e) {
                log("   save failed: " + e);
            }
        }
        phase(Phase.IDLE, null);
    }

    private void onProgress(long got, long total) {
        long now = System.currentTimeMillis();
        if (got < total && now - progressAt < 80) return;
        progressAt = now;
        long dt = Math.max(1, now - transferT0);
        double mbps = (got / 1048576.0) / (dt / 1000.0);
        progress(got, total, mbps);
    }

    // ---------------------------------------------------------------- usb

    private boolean openUsb() {
        iface = null;
        epIn = null;
        epOut = null;
        epEvt = null;
        for (int i = 0; i < device.getInterfaceCount(); i++) {
            UsbInterface u = device.getInterface(i);
            for (int j = 0; j < u.getEndpointCount(); j++) {
                UsbEndpoint e = u.getEndpoint(j);
                if (e.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if ((e.getAddress() & 0x80) != 0) {
                        epIn = e;
                    } else {
                        epOut = e;
                    }
                } else if (e.getType() == UsbConstants.USB_ENDPOINT_XFER_INT
                        && (e.getAddress() & 0x80) != 0) {
                    epEvt = e;
                }
            }
            if (u.getInterfaceClass() == 6 && iface == null) iface = u;
        }
        if (iface == null || epIn == null || epOut == null) {
            log(">>> no still-image interface / bulk endpoints");
            phase(Phase.ERROR, "接口不匹配");
            return false;
        }

        // open -> claim -> talk. Nothing in between (AGENTS.md rule 1).
        conn = usb.openDevice(device);
        if (conn == null) {
            log(">>> openDevice returned null (no USB permission?)");
            phase(Phase.ERROR, "无法打开相机");
            return false;
        }
        boolean claimed = conn.claimInterface(iface, false);
        log("claimInterface = " + claimed);
        if (!claimed) {
            log(">>> cannot claim the interface");
            try {
                conn.close();
            } catch (Throwable ignored) {
            }
            conn = null;
            phase(Phase.ERROR, "无法占用接口");
            return false;
        }
        return true;
    }

    // ---------------------------------------------------------- callbacks

    private boolean onMainThread() {
        return Looper.myLooper() == Looper.getMainLooper();
    }

    private void post(Runnable r) {
        if (onMainThread()) {
            r.run();
        } else {
            main.post(r);
        }
    }

    private void phase(Phase p, String detail) {
        post(() -> cb.onPhase(p, detail));
    }

    private void progress(long got, long total, double mbps) {
        post(() -> cb.onProgress(got, total, mbps));
    }

    private void connected(boolean yes) {
        post(() -> cb.onConnected(yes));
    }

    private void log(String s) {
        Log.i(TAG, s);
        post(() -> cb.onLog(s));
    }

    private void wake() {
        synchronized (lock) {
            lock.notifyAll();
        }
    }
}
