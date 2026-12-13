package dev.a6300.companion.core;

import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;

/**
 * The only owner of the UsbDeviceConnection.
 *
 * Interface invariants (all of them are hard requirements, see AGENTS.md):
 *   - never call setInterface()/setConfiguration(); open -> claim -> talk only
 *   - one command writer: transactions are serialised by the caller
 *   - a zero-length bulk read is a ZLP, not end-of-data
 *   - 0x1009 objects are read in 2 KiB chunks; the chunk size is not tunable
 *   - transact() is for small data phases; objects go through getObject()
 *
 * The transport deliberately does not read the interrupt endpoint: exactly one
 * reader (EventStream) owns 0x83, otherwise a 0xC201 can be swallowed.
 */
public final class PtTransport {

    /** Safe read window measured on the camera: 1-2 KiB. Do not raise. */
    public static final int CHUNK = 2048;

    public interface ChunkSink {
        void write(byte[] buf, int off, int len);
    }

    public interface ProgressSink {
        void onBytes(long got, long total);
    }

    public static final class Response {
        public int code;
        public byte[] data;
        public boolean gotAny;
        public int outResult = -1;
        public long ms;

        public Response() {
        }

        public static Response failed(int code) {
            Response r = new Response();
            r.code = code;
            r.gotAny = true;
            return r;
        }

        public boolean ok() {
            return gotAny && code == Protocol.RC_OK;
        }

        @Override
        public String toString() {
            return (gotAny ? String.format("0x%04x", code) : "NO RESPONSE")
                    + " data=" + (data == null ? 0 : data.length) + "B"
                    + " out=" + outResult + " " + ms + "ms";
        }
    }

    public static final class ObjectResult {
        public final boolean complete;
        public final long got;
        public final long total;

        public ObjectResult(boolean complete, long got, long total) {
            this.complete = complete;
            this.got = got;
            this.total = total;
        }
    }

    private final UsbEndpoint epIn;
    private final UsbEndpoint epOut;
    private final UsbInterface iface;
    private final LogSink log;
    private final byte[] rx = new byte[16384];
    private final byte[] carry = new byte[160 * 1024];

    private UsbDeviceConnection conn;
    private int carryLen;
    private int tid;

    public PtTransport(UsbDeviceConnection conn, UsbInterface iface,
                       UsbEndpoint epIn, UsbEndpoint epOut, LogSink log) {
        this.conn = conn;
        this.iface = iface;
        this.epIn = epIn;
        this.epOut = epOut;
        this.log = log == null ? s -> { } : log;
    }

    /** One PTP transaction: command out, data container(s), response container. */
    public Response transact(int code, int[] params, int timeoutMs) {
        Response r = new Response();
        UsbDeviceConnection c = conn;
        if (c == null) return r;
        try {
            byte[] cmd = PtCodec.command(code, params, ++tid);
            long t0 = System.currentTimeMillis();
            carryLen = 0;
            r.outResult = c.bulkTransfer(epOut, cmd, cmd.length, timeoutMs);
            if (r.outResult < 0) {
                r.ms = System.currentTimeMillis() - t0;
                return r;
            }
            long deadline = t0 + timeoutMs;
            while (System.currentTimeMillis() < deadline) {
                byte[] raw = readContainer(deadline);
                if (raw == null) break;
                PtContainer ctr = PtCodec.parse(raw);
                if (ctr == null) break;
                if (ctr.type == PtCodec.TYPE_DATA) {
                    r.data = raw;
                    r.gotAny = true;
                    continue;
                }
                if (ctr.type == PtCodec.TYPE_RESPONSE) {
                    r.code = ctr.code;
                    r.gotAny = true;
                    break;
                }
                if (ctr.type == PtCodec.TYPE_EVENT) {
                    log.line("   event 0x" + Integer.toHexString(ctr.code));
                    continue;
                }
                break;
            }
            r.ms = System.currentTimeMillis() - t0;
        } catch (Throwable t) {
            log.line("ptp 0x" + Integer.toHexString(code) + ": " + t);
        }
        return r;
    }

    /**
     * One 0x1009 GetObject, streamed. The data container must be the first
     * thing read; an object only gets one chance, so callers ask 0x1008 first.
     */
    public ObjectResult getObject(int handle, ChunkSink sink, ProgressSink progress) {
        UsbDeviceConnection c = conn;
        if (c == null) return new ObjectResult(false, 0, 0);
        long t0 = System.currentTimeMillis();
        try {
            carryLen = 0;                       // the data phase starts on a clean boundary
            byte[] cmd = PtCodec.command(Protocol.GET_OBJECT, new int[]{handle}, ++tid);
            int w = c.bulkTransfer(epOut, cmd, cmd.length, 8000);
            if (w < 0) {
                log.line("   command write failed: " + w);
                return new ObjectResult(false, 0, 0);
            }

            int n = c.bulkTransfer(epIn, rx, rx.length, 8000);
            if (n < 12) {
                log.line("   first read: " + n + " bytes");
                return new ObjectResult(false, 0, 0);
            }
            int length = PtCodec.u32(rx, 0);
            int type = PtCodec.u16(rx, 4);
            int code = PtCodec.u16(rx, 6);
            log.line(String.format("   container len=%d type=%d code=0x%04x (first read %d B)",
                    length, type, code, n));
            if (type == PtCodec.TYPE_RESPONSE) {
                log.line("   response only -- no data phase (object gone)");
                return new ObjectResult(false, 0, 0);
            }
            if (type != PtCodec.TYPE_DATA) {
                log.line("   unexpected container type");
                return new ObjectResult(false, 0, 0);
            }

            long total = Math.max(0, length - 12);
            long got = Math.min(total, Math.max(0, n - 12));
            if (got > 0) sink.write(rx, 12, (int) got);
            if (progress != null) progress.onBytes(got, total);

            byte[] chunk = new byte[CHUNK];
            while (got < total) {
                int want = (int) Math.min(CHUNK, total - got);
                int r = c.bulkTransfer(epIn, chunk, want, 8000);
                if (r <= 0) {
                    log.line("   short read at " + got + "/" + total + " (" + r + ")");
                    break;
                }
                sink.write(chunk, 0, r);
                got += r;
                if (progress != null) progress.onBytes(got, total);
            }

            int rn = c.bulkTransfer(epIn, rx, rx.length, 4000);
            if (rn >= 12) {
                log.line(String.format("   response 0x%04x", PtCodec.u16(rx, 6)));
            }

            long dt = System.currentTimeMillis() - t0;
            double mbs = dt > 0 ? (got / 1048576.0) / (dt / 1000.0) : 0;
            log.line(String.format("   got %d/%d bytes in %d ms (%.1f MB/s)", got, total, dt, mbs));
            return new ObjectResult(total > 0 && got >= total, got, total);
        } catch (Throwable t) {
            log.line("   getObject: " + t);
            return new ObjectResult(false, 0, 0);
        }
    }

    /** Release the claim and close. Never sends SET_INTERFACE. */
    public void close() {
        UsbDeviceConnection c = conn;
        conn = null;
        if (c == null) return;
        try {
            if (iface != null) c.releaseInterface(iface);
        } catch (Throwable ignored) {
            // the device may already be gone; close still matters
        }
        try {
            c.close();
        } catch (Throwable ignored) {
        }
    }

    public boolean isOpen() {
        return conn != null;
    }

    private byte[] readContainer(long deadline) {
        while (System.currentTimeMillis() < deadline) {
            UsbDeviceConnection c = conn;
            if (c == null) return null;
            if (carryLen >= 4) {
                int len = PtCodec.u32(carry, 0);
                if (len < 4 || len > carry.length) {
                    log.line("   bad container length " + len + ", dropping carry");
                    carryLen = 0;
                    return null;
                }
                if (carryLen >= len) {
                    byte[] out = new byte[len];
                    System.arraycopy(carry, 0, out, 0, len);
                    carryLen -= len;
                    System.arraycopy(carry, len, carry, 0, carryLen);
                    return out;
                }
            }
            int remain = (int) Math.max(1, deadline - System.currentTimeMillis());
            int n = c.bulkTransfer(epIn, rx, rx.length, remain);
            if (n < 0) return null;           // timeout / pipe error
            if (n == 0) continue;             // ZLP: NOT end of data
            if (carryLen + n > carry.length) {
                log.line("   carry overflow, dropping");
                carryLen = 0;
                continue;
            }
            System.arraycopy(rx, 0, carry, carryLen, n);
            carryLen += n;
        }
        return null;
    }
}
