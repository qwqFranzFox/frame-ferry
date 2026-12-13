package dev.a6300.companion.data;

import dev.a6300.companion.core.ShotFormat;

/**
 * Which formats get written to the album. Pure, so the rule is testable.
 *
 * Downloading is unaffected: the object is always read to the end (one 0x1009
 * per object, and an unread object wedges the camera). This only decides
 * whether the bytes are handed to {@link ShotStore}.
 */
public final class SavePolicy {

    public static final SavePolicy ALL = new SavePolicy(true, true);

    public final boolean jpeg;
    public final boolean raw;

    public SavePolicy(boolean jpeg, boolean raw) {
        this.jpeg = jpeg;
        this.raw = raw;
    }

    /** Nothing selected means nothing is kept; the UI refuses to get here. */
    public boolean none() {
        return !jpeg && !raw;
    }

    public boolean allows(ShotFormat format) {
        if (format == null) return false;
        switch (format) {
            case JPEG:
                return jpeg;
            case ARW:
                return raw;
            default:
                // unknown payloads are not JPEG or RAW: keep them if either
                // format is wanted, so a surprise file is never silently lost
                return jpeg || raw;
        }
    }

    @Override
    public String toString() {
        return "JPEG=" + jpeg + ", RAW=" + raw;
    }
}
