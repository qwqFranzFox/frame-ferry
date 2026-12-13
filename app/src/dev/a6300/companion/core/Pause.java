package dev.a6300.companion.core;

/** Blocking pause that never propagates an interrupt: shutdown is flag-driven. */
public final class Pause {

    private Pause() {
    }

    public static void ms(long ms) {
        if (ms <= 0) return;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            // the controller decides when to stop; an interrupt is not a state
        }
    }
}
