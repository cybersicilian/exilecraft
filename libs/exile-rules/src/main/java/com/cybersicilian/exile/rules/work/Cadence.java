package com.cybersicilian.exile.rules.work;

/**
 * Working in time (docs/station-work.md § Working in time): how well a hand keeps a station's {@link Phrase}. A stroke
 * that lands on the beat builds the swing, and one that lands true builds it twice as fast; a rushed one halves it; a
 * late one keeps it, so there is time to load the next piece; a long pause ends it. The deeper the swing, the more each
 * stroke does, and a phrase struck in time from its first beat to its last ends in a flourish worth a stroke more.
 *
 * <p>Nothing is taken from a hand that ignores the beat: every stroke is worth at least one, and a full swing does a
 * little more than holding the button down ({@link #HELD_GAP}) with a third of the strokes. Pure rule, no Minecraft.
 *
 * @param run  how far the swing has built, up to {@link #FULL}
 * @param last the game time of the last counted stroke
 * @param beat the beat of the phrase that stroke was
 */
public record Cadence(int run, long last, int beat) {
    /** How far it builds before the swing is found, and before it is full. */
    public static final int FOUND = 2, FULL = 6;
    /** Ticks either side of the beat that still count as in time at level 1, and that count as true at any. */
    public static final int WINDOW = 3, TRUE = 1;
    /** Levels of the station's skill that widen the window by a tick, and the most they add. */
    static final int WIDEN_EVERY = 30, WIDEN_MOST = 2;
    /** A stroke later than this many tempos starts over. */
    static final int LAPSE = 4;
    /** Ticks between strokes while the use button is held down. */
    static final int HELD_GAP = 4;

    /** No swing yet. */
    public static final Cadence NONE = new Cadence(0, Long.MIN_VALUE / 2);

    /** How a stroke landed. */
    public enum Hit {
        RUSHED, GOOD, TRUE, LATE;

        public boolean inTime() { return this == GOOD || this == TRUE; }
    }

    /** At the first beat. */
    public Cadence(int run, long last) { this(run, last, 0); }

    /** Ticks either side of the beat that count as in time for a hand of {@code level}. */
    public static int window(int level) {
        return WINDOW + Math.max(0, Math.min(WIDEN_MOST, level / WIDEN_EVERY));
    }

    /** How a stroke lands that comes {@code waited} ticks after one whose beat waits {@code gap}. */
    public static Hit hit(double waited, int gap, int window) {
        double off = waited - gap;
        if (Math.abs(off) <= TRUE) return Hit.TRUE;
        // a held button never lands in time, however short the beat or wide the window
        if (off < 0) return -off <= window && waited > HELD_GAP ? Hit.GOOD : Hit.RUSHED;
        return off <= window ? Hit.GOOD : Hit.LATE;
    }

    /** How a stroke at {@code now} lands. */
    public Hit hit(long now, int tempo, int window, Phrase phrase) {
        return hit((double) (now - last), phrase.gap(beat, tempo), window);
    }

    /** The swing after a stroke at {@code now}; out of time, the phrase starts again from its first beat. */
    public Cadence stroke(long now, int tempo, int window, Phrase phrase) {
        long gap = now - last;
        if (gap < 0 || gap > (long) LAPSE * tempo) return new Cadence(0, now);
        return switch (hit(now, tempo, window, phrase)) {
            case TRUE -> new Cadence(Math.min(FULL, run + 2), now, (beat + 1) % phrase.beats());
            case GOOD -> new Cadence(Math.min(FULL, run + 1), now, (beat + 1) % phrase.beats());
            case RUSHED -> new Cadence(run / 2, now);
            case LATE -> new Cadence(run, now);
        };
    }

    /** Whether a stroke at {@code now} ends the phrase, every beat of it in time. */
    public boolean flourish(long now, int tempo, int window, Phrase phrase) {
        return beat + 1 == phrase.beats() && hit(now, tempo, window, phrase).inTime();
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
