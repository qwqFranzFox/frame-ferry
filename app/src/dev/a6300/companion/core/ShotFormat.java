package dev.a6300.companion.core;

/**
 * The kinds of object the camera hands us. Chosen from the bytes, never from a
 * filename hint: the camera decides, we look at the magic number.
 */
public enum ShotFormat {
    JPEG("JPG", "image/jpeg"),
    ARW("ARW", "image/x-sony-arw"),
    UNKNOWN("BIN", "application/octet-stream");

    public final String extension;
    public final String mime;

    ShotFormat(String extension, String mime) {
        this.extension = extension;
        this.mime = mime;
    }

    public boolean isRaw() {
        return this == ARW;
    }
}
