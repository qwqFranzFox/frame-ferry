package dev.frame.ferry.data;

import dev.frame.ferry.core.ShotFormat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The one place that knows what an imported file is called. Pure. */
public final class ShotNaming {

    private ShotNaming() {
    }

    /** A6300-20261206-223045.JPG -- camera time is local time. */
    public static String fileName(ShotFormat format, long takenAtMs) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US);
        return "A6300-" + fmt.format(new Date(takenAtMs)) + "." + format.extension;
    }
}
