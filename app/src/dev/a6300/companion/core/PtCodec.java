package dev.a6300.companion.core;

import java.nio.charset.StandardCharsets;

/**
 * The byte-level half of PTP. Everything here is pure: no USB, no Android, no
 * I/O. That is deliberate -- this is the part we can test on the JVM without a
 * camera, and it is the part every other layer depends on.
 */
public final class PtCodec {

    public static final int TYPE_COMMAND = 1;
    public static final int TYPE_DATA = 2;
    public static final int TYPE_RESPONSE = 3;
    public static final int TYPE_EVENT = 4;

    private static final byte[] JPEG_SOI = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] JPEG_EOI = {(byte) 0xFF, (byte) 0xD9};

    private PtCodec() {
    }

    public static byte[] command(int code, int[] params, int tid) {
        int n = params == null ? 0 : params.length;
        byte[] cmd = new byte[12 + 4 * n];
        putInt(cmd, 0, cmd.length);
        putShort(cmd, 4, TYPE_COMMAND);
        putShort(cmd, 6, code);
        putInt(cmd, 8, tid);
        for (int i = 0; i < n; i++) {
            putInt(cmd, 12 + 4 * i, params[i]);
        }
        return cmd;
    }

    /** Returns null when the buffer cannot even hold a container header. */
    public static PtContainer parse(byte[] b) {
        if (b == null || b.length < 12) return null;
        int len = u32(b, 0);
        if (len < 12) return null;
        int usable = Math.min(len, b.length);
        int n = Math.max(0, (usable - 12) / 4);
        int[] params = new int[n];
        for (int i = 0; i < n; i++) {
            params[i] = u32(b, 12 + 4 * i);
        }
        return new PtContainer(len, u16(b, 4), u16(b, 6), u32(b, 8), params);
    }

    /** 0x1008 data container -> ObjectInfo. Never throws on short input. */
    public static ObjectInfo objectInfo(byte[] container) {
        if (container == null || container.length < 12 + 0x34 + 1) return ObjectInfo.none();
        int p = 12;
        int format = u16(container, p + 4);
        int size = u32(container, p + 8);
        String name = "";
        int nameLen = container[p + 0x34] & 0xFF;
        if (nameLen > 0 && p + 0x35 + nameLen * 2 <= container.length) {
            name = cleanName(new String(container, p + 0x35, nameLen * 2,
                    StandardCharsets.UTF_16LE));
        }
        return new ObjectInfo(true, format, size, name);
    }

    /**
     * The camera's filename field is u8-length-prefixed and sometimes carries a
     * NUL and junk past the name (seen in logs as "DSC01281.JPG\uFFFD\uFFFD").
     */
    static String cleanName(String raw) {
        if (raw == null) return "";
        int end = raw.length();
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == '\u0000' || Character.isISOControl(ch)) {
                end = i;
                break;
            }
        }
        while (end > 0) {
            char ch = raw.charAt(end - 1);
            if (ch == '\uFFFD' || Character.isISOControl(ch) || Character.isWhitespace(ch)) {
                end--;
            } else {
                break;
            }
        }
        return raw.substring(0, end);
    }

    /**
     * The live-view data container is a Sony header + JPEG + zero padding +
     * a preview JPEG. Return the first complete JPEG, or null.
     */
    public static byte[] jpeg(byte[] container) {
        if (container == null) return null;
        int start = indexOf(container, JPEG_SOI, 0);
        if (start < 0) return null;
        int end = lastIndexOf(container, JPEG_EOI);
        if (end < 0 || end < start) return null;
        byte[] out = new byte[end + 2 - start];
        System.arraycopy(container, start, out, 0, out.length);
        return out;
    }

    /**
     * Which format is this object? JPEG if it starts with SOI; ARW if it starts
     * with a TIFF header (Sony RAW is TIFF-based). Anything else stays unknown.
     */
    public static ShotFormat sniff(byte[] object) {
        if (object == null || object.length < 4) return ShotFormat.UNKNOWN;
        if ((object[0] & 0xFF) == 0xFF && (object[1] & 0xFF) == 0xD8
                && (object[2] & 0xFF) == 0xFF) {
            return ShotFormat.JPEG;
        }
        boolean littleTiff = object[0] == 0x49 && object[1] == 0x49
                && object[2] == 0x2A && object[3] == 0x00;
        boolean bigTiff = object[0] == 0x4D && object[1] == 0x4D
                && object[2] == 0x00 && object[3] == 0x2A;
        if (littleTiff || bigTiff) return ShotFormat.ARW;
        return ShotFormat.UNKNOWN;
    }

    public static int u16(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8);
    }

    public static int u32(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8)
                | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
    }

    public static void putShort(byte[] b, int o, int v) {
        b[o] = (byte) (v & 0xFF);
        b[o + 1] = (byte) ((v >> 8) & 0xFF);
    }

    public static void putInt(byte[] b, int o, int v) {
        b[o] = (byte) (v & 0xFF);
        b[o + 1] = (byte) ((v >> 8) & 0xFF);
        b[o + 2] = (byte) ((v >> 16) & 0xFF);
        b[o + 3] = (byte) ((v >> 24) & 0xFF);
    }

    public static int indexOf(byte[] hay, byte[] needle, int from) {
        outer:
        for (int i = Math.max(0, from); i + needle.length <= hay.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (hay[i + j] != needle[j]) continue outer;
            }
            return i;
        }
        return -1;
    }

    public static int lastIndexOf(byte[] hay, byte[] needle) {
        outer:
        for (int i = hay.length - needle.length; i >= 0; i--) {
            for (int j = 0; j < needle.length; j++) {
                if (hay[i + j] != needle[j]) continue outer;
            }
            return i;
        }
        return -1;
    }
}
