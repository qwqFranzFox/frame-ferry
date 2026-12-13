package dev.frame.ferry.core;

import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;

import java.util.Arrays;

/**
 * The single reader of the interrupt endpoint 0x83. The camera stops producing
 * live-view frames if nobody drains it, but if two threads read it one of them
 * can swallow a 0xC201. So: one thread, from connect to close.
 */
public final class EventStream {

    public interface Sink {
        void onEvent(int code, int[] params);
    }

    private final UsbDeviceConnection conn;
    private final UsbEndpoint ep;
    private final LogSink log;
    private final Sink sink;

    private volatile boolean running;
    private Thread thread;

    public EventStream(UsbDeviceConnection conn, UsbEndpoint ep, LogSink log, Sink sink) {
        this.conn = conn;
        this.ep = ep;
        this.log = log == null ? s -> { } : log;
        this.sink = sink;
    }

    public void start() {
        if (ep == null || thread != null) return;
        running = true;
        thread = new Thread(this::loop, "frameferry-evt");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
        Thread t = thread;
        thread = null;
        if (t != null) {
            try {
                t.join(600);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void loop() {
        byte[] buf = new byte[64];
        int count = 0;
        log.line("event thread started");
        while (running) {
            UsbDeviceConnection c = conn;
            if (c == null) break;
            int n;
            try {
                n = c.bulkTransfer(ep, buf, buf.length, 200);
            } catch (Throwable t) {
                break;
            }
            if (n >= 12) {
                // one interrupt packet can carry more than one 16-byte event container
                int off = 0;
                while (off + 12 <= n) {
                    int len = PtCodec.u32(buf, off);
                    if (len < 12 || off + len > n) break;
                    PtContainer ctr = PtCodec.parse(
                            Arrays.copyOfRange(buf, off, off + len));
                    if (ctr != null && ctr.type == PtCodec.TYPE_EVENT) {
                        count++;
                        log.line(String.format("   evt 0x%04x #%d%s", ctr.code, count,
                                paramsText(ctr.params)));
                        if (sink != null) sink.onEvent(ctr.code, ctr.params);
                    }
                    off += len;
                }
            }
        }
        log.line("event thread stopped, " + count + " events");
    }

    private static String paramsText(int[] params) {
        StringBuilder sb = new StringBuilder();
        for (int p : params) sb.append(String.format(" 0x%x", p));
        return sb.toString();
    }
}
