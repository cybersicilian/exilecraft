package com.cybersicilian.exile.rules.perf;

import java.util.Arrays;
import java.util.function.DoubleSupplier;

/**
 * Watches frame times and says when the current tier is too heavy for the machine. Frames are counted only while
 * they say something about the settings (the caller passes {@code eligible = false} on menus, while paused, out of
 * focus or with no world). After a warm-up (world join, a tier change: chunks are still meshing), frames fall into
 * windows of {@link Settings#windowSeconds}; a window whose median fps is under the floor is a strike, and
 * {@link Settings#strikes} strikes in a row mean "step down". A good window clears the strikes.
 *
 * <p>The median, not the mean, so one hitch (an autosave, a chunk burst) never lowers anyone's graphics; a sustained
 * low rate does. The floor is never above what the fps limit allows ({@link #floorUnder}). Never steps up: a guess
 * that is too low costs looks, a guess too high costs play, and the player can always pick a tier.
 */
public final class FpsWatch {
    public record Settings(double warmupSeconds, double windowSeconds, int strikes) {
        public static final Settings DEFAULTS = new Settings(60, 30, 2);
    }

    private final Settings settings;
    private long[] frames = new long[512];
    private int count;
    private long windowNanos;
    private long warmupNanos;
    private int strikes;
    private double lastMedianFps;

    public FpsWatch(Settings settings) {
        this.settings = settings;
        reset();
    }

    /** Start over with a warm-up: after joining a world or changing tier. */
    public void reset() {
        count = 0;
        windowNanos = 0;
        warmupNanos = 0;
        strikes = 0;
    }

    /**
     * One rendered frame.
     *
     * @param frameNanos how long the frame took
     * @param eligible   whether this frame counts (in a world, focused, unpaused, no screen open)
     * @param floorFps   the tier's floor, already passed through {@link #floorUnder}
     * @return true when the tier should step down (the watch then starts over)
     */
    public boolean onFrame(long frameNanos, boolean eligible, double floorFps) {
        return record(frameNanos, eligible) && evaluate(floorFps);
    }

    /** Read the current limit only on the frame that closes a window. Pass a reusable supplier. */
    public boolean onFrame(long frameNanos, boolean eligible, DoubleSupplier floorFps) {
        return record(frameNanos, eligible) && evaluate(floorFps.getAsDouble());
    }

    private boolean record(long frameNanos, boolean eligible) {
        if (!eligible || frameNanos <= 0) return false;
        if (warmupNanos < seconds(settings.warmupSeconds())) {
            warmupNanos += frameNanos;
            return false;
        }
        if (count == frames.length) frames = Arrays.copyOf(frames, count * 2);
        frames[count++] = frameNanos;
        windowNanos += frameNanos;
        if (windowNanos < seconds(settings.windowSeconds())) return false;
        return true;
    }

    private boolean evaluate(double floorFps) {
        // The next window overwrites this prefix. No sorted copy needs to survive evaluation.
        Arrays.sort(frames, 0, count);
        lastMedianFps = 1e9 / frames[count / 2];
        count = 0;
        windowNanos = 0;
        strikes = lastMedianFps < floorFps ? strikes + 1 : 0;
        if (strikes >= settings.strikes()) {
            reset();
            return true;
        }
        return false;
    }

    /** The median fps of the last finished window (0 before the first). */
    public double lastMedianFps() {
        return lastMedianFps;
    }

    /** Strikes so far in a row. */
    public int strikes() {
        return strikes;
    }

    /**
     * The floor the watch may hold a tier to: the tier's own, but never above 85% of an fps limit (a 60 Hz vsync or a
     * player's frame cap must not read as a weak machine). {@code limitFps <= 0} means no limit.
     */
    public static double floorUnder(double tierFloor, double limitFps) {
        return limitFps > 0 ? Math.min(tierFloor, limitFps * 0.85) : tierFloor;
    }

    private static long seconds(double s) {
        return (long) (s * 1e9);
    }
}
