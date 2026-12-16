package com.cybersicilian.exile.rules.work;

/**
 * Working in time (docs/station-work.md § Working in time): how well a hand keeps a station's tempo. A stroke that
 * lands about one tempo after the last builds the swing; a rushed one halves it; a late one keeps it, so there is time
 * to load the next piece; a long pause ends it. The deeper the swing, the more each stroke does.
 *
 * <p>Nothing is taken from a hand that ignores the tempo: every stroke is worth at least one, and a full swing does a
 * little more than holding the button down ({@link #HELD_GAP}) with a third of the strokes. Pure rule, no Minecraft.
 *
 * @param run  strokes landed in time, up to {@link #FULL}
 * @param last the game time of the last counted stroke
 */
public record Cadence(int run, long last) {
    /** Strokes in time before the swing is found, and before it is full. */
    public static final int FOUND = 2, FULL = 6;
    /** Ticks either side of the tempo that still count as in time at level 1. */
    public static final int WINDOW = 3;
    /** Levels of the station's skill that widen the window by a tick, and the most they add. */
    static final int WIDEN_EVERY = 30, WIDEN_MOST = 2;
    /** A stroke later than this many tempos starts over. */
    static final int LAPSE = 4;
    /** Ticks between strokes while the use button is held down. */
    static final int HELD_GAP = 4;

    /** No swing yet. */
    public static final Cadence NONE = new Cadence(0, Long.MIN_VALUE / 2);

    /** Ticks either side of the tempo that count as in time for a hand of {@code level}. */
    public static int window(int level) {
        return WINDOW + Math.max(0, Math.min(WIDEN_MOST, level / WIDEN_EVERY));
    }

    /** Whether a stroke at {@code now} lands in time after the last. */
    public boolean inTime(long now, int tempo, int window) {
        return Math.abs(now - last - tempo) <= window;
    }

    /** The swing after a stroke at {@code now}. */
    public Cadence stroke(long now, int tempo, int window) {
        long gap = now - last;
        int next;
        if (gap < 0 || gap > (long) LAPSE * tempo) next = 0;
        else if (inTime(now, tempo, window)) next = Math.min(FULL, run + 1);
        else if (gap < tempo) next = run / 2;
        else next = run;
        return new Cadence(next, now);
    }

    /** How deep the swing is: 0 none, 1 found, 2 full. */
    public int depth() {
        return run >= FULL ? 2 : run >= FOUND ? 1 : 0;
    }

    /** What this stroke is worth, in plain strokes, at a station of {@code tempo} ticks. */
    public int worth(int tempo) {
        int full = Math.ceilDiv(Math.max(1, tempo), HELD_GAP) + 1;
        return switch (depth()) {
            case 0 -> 1;
            case 1 -> (full + 1) / 2;
            default -> full;
        };
    }
}
