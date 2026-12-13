package dev.a6300.companion.core;

/**
 * The 0x1008 answer: what is pending on a virtual handle.
 *
 * The payload starts 12 bytes into the data container:
 *   format @ +4, size @ +8, UTF-16LE filename @ +0x34 (u8 length prefix).
 */
public final class ObjectInfo {

    private static final ObjectInfo NONE = new ObjectInfo(false, 0, 0, "");

    public final boolean ok;
    public final int format;
    public final int size;
    public final String name;

    public ObjectInfo(boolean ok, int format, int size, String name) {
        this.ok = ok;
        this.format = format;
        this.size = size;
        this.name = name == null ? "" : name;
    }

    public static ObjectInfo none() {
        return NONE;
    }

    @Override
    public String toString() {
        return ok ? String.format("size=%d fmt=0x%04x name=%s", size, format, name)
                : "no object info";
    }
}
