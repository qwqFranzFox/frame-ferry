package dev.a6300.companion.core;

/**
 * PTP session lifecycle: open + the official SDIO handshake, reopen for a
 * transfer, and the graceful close.
 *
 * The command order and the duplicated GetExtDeviceInfo are load-bearing
 * (docs/PROTOCOL.md §3). They are copied verbatim from the working client and
 * must not be "cleaned up" without a camera on the bench.
 */
public final class PtSession {

    private final PtTransport transport;
    private final LogSink log;
    private boolean open;

    public PtSession(PtTransport transport, LogSink log) {
        this.transport = transport;
        this.log = log == null ? s -> { } : log;
    }

    public boolean isOpen() {
        return open;
    }

    public boolean open() {
        PtTransport.Response r = transport.transact(Protocol.OPEN_SESSION, new int[]{1}, 8000);
        if (r.code == Protocol.RC_SESSION_ALREADY_OPEN) {
            log.line("OpenSession -> SessionAlreadyOpen, closing the leftover");
            transport.transact(Protocol.CLOSE_SESSION, new int[0], 8000);
            r = transport.transact(Protocol.OPEN_SESSION, new int[]{1}, 8000);
        }
        if (!r.ok()) {
            log.line(">>> no session: " + r);
            return false;
        }
        open = true;
        log.line("OpenSession(1) ok");

        transport.transact(Protocol.SDIO_CONNECT, new int[]{1, 0, 0}, 8000);
        transport.transact(Protocol.SDIO_CONNECT, new int[]{2, 0, 0}, 8000);
        transport.transact(Protocol.GET_EXT_DEVICE_INFO, new int[]{200}, 8000);
        transport.transact(Protocol.SDIO_CONNECT, new int[]{3, 0, 0}, 8000);
        transport.transact(Protocol.GET_EXT_DEVICE_INFO, new int[]{200}, 8000); // twice, on purpose
        log.line("handshake done");
        return true;
    }

    /**
     * A transfer has to happen in a fresh session:
     * CloseSession -> settle -> OpenSession + handshake + GetDeviceInfo.
     */
    public boolean reopenForTransfer(long settleMs) {
        transport.transact(Protocol.CLOSE_SESSION, new int[0], 8000);
        open = false;
        log.line("  settled, reopening the session");
        Pause.ms(settleMs);
        if (!open()) return false;
        transport.transact(Protocol.GET_DEVICE_INFO, new int[0], 8000); // preflight
        return true;
    }

    /** 0x1008: one question, never a poll loop. */
    public ObjectInfo info(int handle) {
        PtTransport.Response r = transport.transact(Protocol.GET_OBJECT_INFO,
                new int[]{handle}, 8000);
        if (!r.ok() || r.data == null) return ObjectInfo.none();
        return PtCodec.objectInfo(r.data);
    }

    /**
     * The only shutdown that exists for this camera. Idempotent; safe to call
     * from a finally block even if the link already died.
     */
    public void closeQuietly() {
        if (!open) return;
        open = false;
        transport.transact(Protocol.CLOSE_SESSION, new int[0], 4000);
    }
}
