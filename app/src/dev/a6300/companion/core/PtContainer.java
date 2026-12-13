package dev.a6300.companion.core;

/** A parsed PTP container: u32 length | u16 type | u16 code | u32 tid | params... */
public final class PtContainer {

    public final int length;
    public final int type;
    public final int code;
    public final int tid;
    public final int[] params;

    public PtContainer(int length, int type, int code, int tid, int[] params) {
        this.length = length;
        this.type = type;
        this.code = code;
        this.tid = tid;
        this.params = params == null ? new int[0] : params;
    }

    @Override
    public String toString() {
        return String.format("len=%d type=%d code=0x%04x tid=%d", length, type, code, tid);
    }
}
