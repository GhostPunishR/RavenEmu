package com.ravenemu.app.ui.player;

/** How many of the console's frames run in a second, measured over the time
 * between two pictures about a second apart. Plain values in and out; one
 * thread only (the emulation's). */
final class SpeedMeter {
    private static final long WINDOW_NANOS = 1_000_000_000L;
    private boolean started;
    private long since;
    private int frames;

    /** Forgets what was counted: a pause, or another speed asked for. */
    void restart() { started = false; }

    /** The console frames run for the picture drawn at `now`. Returns their
     * rate since the last answer, once a second; -1 in between. */
    double add(int run, long now) {
        if (!started) {
            // The frames of this first picture ran before the count starts.
            started = true;
            since = now;
            frames = 0;
            return -1;
        }
        frames += run;
        long elapsed = now - since;
        if (elapsed < WINDOW_NANOS) return -1;
        double rate = frames * 1e9 / elapsed;
        since = now;
        frames = 0;
        return rate;
    }
}
