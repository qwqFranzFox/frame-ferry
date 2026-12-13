package dev.a6300.companion.ui;

import android.content.Context;
import android.content.res.Configuration;

/**
 * Two layout families, chosen by width in dp -- the same threshold Material uses
 * for a navigation rail, which is what this app does with the extra room.
 *
 * Phones stay portrait-locked and never qualify; {@link #wide} only becomes
 * true on tablets, in either orientation.
 */
public final class Breakpoints {

    /** >= 700 dp wide: rail navigation + a two-pane shutter screen. */
    public static final int WIDE_DP = 700;

    /** >= 600 dp smallest width: a tablet, free to rotate. */
    public static final int TABLET_SW_DP = 600;

    private Breakpoints() {
    }

    /**
     * Wide enough for the rail + two panes, and actually a tablet: a phone in
     * landscape fullscreen is 792 dp wide but must keep its phone layout (its
     * chrome is hidden there anyway, and rotating back would otherwise rebuild).
     */
    public static boolean wide(Context c) {
        Configuration cfg = c.getResources().getConfiguration();
        return cfg.screenWidthDp >= WIDE_DP && cfg.smallestScreenWidthDp >= TABLET_SW_DP;
    }

    public static boolean tablet(Context c) {
        return c.getResources().getConfiguration().smallestScreenWidthDp >= TABLET_SW_DP;
    }

    public static boolean landscape(Context c) {
        return c.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
    }
}
