package dev.a6300.companion.core;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * Live view has no "enable" command: it is the side effect of the handshake and
 * repeated 0x9209 property polling. Every frame must be interleaved with one
 * 0x9209 or the camera answers 0x200F after a few frames.
 */
public final class LiveView {

    public interface Frames {
        void onFrame(Bitmap bmp);

        void onFps(double fps, int frames);
    }

    private final PtTransport transport;
    private final LogSink log;
    private final Frames frames;
    private final BooleanSupplier shouldRun;
    private final BooleanSupplier shotPending;

    public LiveView(PtTransport transport, LogSink log, Frames frames,
                    BooleanSupplier shouldRun, BooleanSupplier shotPending) {
        this.transport = transport;
        this.log = log == null ? s -> { } : log;
        this.frames = frames;
        this.shouldRun = shouldRun;
        this.shotPending = shotPending;
    }

    /** Blocks until live view is no longer wanted or the camera drops it. */
    public void run() {
        for (int i = 0; i < 9 && shouldRun.getAsBoolean(); i++) {   // this arms the viewfinder
            transport.transact(Protocol.DEVICE_PROP, new int[0], 8000);
            Pause.ms(60);
        }
        if (!shouldRun.getAsBoolean()) {
            log.line("live view cancelled before arming");
            return;
        }
        log.line("armed; pulling frames");

        int total = 0;
        int shown = 0;
        int framesInWindow = 0;
        long fpsT0 = System.currentTimeMillis();

        while (shouldRun.getAsBoolean() && !shotPending.getAsBoolean()) {
            PtTransport.Response poll =
                    transport.transact(Protocol.DEVICE_PROP, new int[0], 8000);
            PtTransport.Response info =
                    transport.transact(Protocol.GET_OBJECT_INFO, new int[]{Protocol.HANDLE_LIVE}, 8000);
            PtTransport.Response blob = info.ok()
                    ? transport.transact(Protocol.GET_OBJECT, new int[]{Protocol.HANDLE_LIVE}, 15000)
                    : PtTransport.Response.failed(info.code);

            if (total < 3) {
                log.line(String.format(Locale.US,
                        "frame #%d  9209=%s (%dB)  1008=%s (%dB)  1009=%s (%dB)",
                        total, hex(poll.code), size(poll.data),
                        hex(info.code), size(info.data),
                        hex(blob.code), size(blob.data)));
            }
            if (!info.ok() || !blob.ok()) {
                log.line(">>> viewfinder dropped by the camera at frame " + total);
                break;
            }
            total++;
            byte[] jpeg = PtCodec.jpeg(blob.data);
            if (jpeg != null) {
                Bitmap bmp = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
                if (bmp != null) {
                    shown++;
                    frames.onFrame(bmp);
                }
            }
            framesInWindow++;

            long dt = System.currentTimeMillis() - fpsT0;
            if (dt >= 2000) {
                double fps = framesInWindow * 1000.0 / dt;
                frames.onFps(fps, framesInWindow);
                framesInWindow = 0;
                fpsT0 = System.currentTimeMillis();
            }
            Pause.ms(35);
        }
        log.line("live view ended after " + total + " frame(s), shown " + shown);
    }

    private static String hex(int v) {
        return String.format("0x%04x", v);
    }

    private static int size(byte[] b) {
        return b == null ? 0 : b.length;
    }
}
