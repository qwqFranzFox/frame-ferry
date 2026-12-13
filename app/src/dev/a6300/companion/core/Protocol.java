package dev.a6300.companion.core;

/**
 * Protocol constants observed on the ILCE-6300 in PC Remote mode.
 * Black-box observations only -- see docs/PROTOCOL.md.
 */
public final class Protocol {

    public static final int HANDLE_PHOTO = 0xFFFFC001;
    public static final int HANDLE_LIVE = 0xFFFFC002;

    public static final int OPEN_SESSION = 0x1002;
    public static final int CLOSE_SESSION = 0x1003;
    public static final int GET_DEVICE_INFO = 0x1001;
    public static final int GET_OBJECT_INFO = 0x1008;
    public static final int GET_OBJECT = 0x1009;
    public static final int SDIO_CONNECT = 0x9201;
    public static final int GET_EXT_DEVICE_INFO = 0x9202;
    public static final int DEVICE_PROP = 0x9209;

    public static final int RC_OK = 0x2001;
    public static final int RC_SESSION_ALREADY_OPEN = 0x201E;

    public static final int EVENT_OBJECT_ADDED = 0xC201;
    public static final int EVENT_OBJECT_RELEASED = 0xC202;
    public static final int EVENT_PROP_CHANGED = 0xC203;

    private Protocol() {
    }
}
