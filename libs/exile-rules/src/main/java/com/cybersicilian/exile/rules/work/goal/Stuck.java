package com.cybersicilian.exile.rules.work.goal;

/**
 * A walker's stuck watch (#2508), after Millénaire's stuck delay and recovery action: while walking to a goal, a
 * walker that gets no nearer for {@code limit} ticks first looks for a fresh path, then (if it still gets nowhere)
 * hops to a free spot beside the goal, as Millénaire's villagers jump to an unreachable destination; a third time it
 * gives the goal up. Progress is a gain of at least {@link #GAIN} blocks on the best distance so far.
 */
public final class Stuck {
    public enum Step { GOING, REPATH, HOP, GIVE_UP }

    public static final double GAIN = 0.5;
    private int limit;
    private long since = -1;
    private double best = Double.MAX_VALUE;
    private int tries;

    public Stuck(int limit) {
        this.limit = Math.max(1, limit);
    }

    /** Sets the delay for the goal in hand. */
    public void limit(int ticks) {
        this.limit = Math.max(1, ticks);
    }

    /** One tick of walking, {@code distance} blocks from the goal at game time {@code now}. */
    public Step travel(long now, double distance) {
        if (since < 0 || distance < best - GAIN) {
            since = now;
            best = distance;
            return Step.GOING;
        }
        if (now - since < limit) return Step.GOING;
        since = now;
        best = distance;
        return switch (++tries) {
            case 1 -> Step.REPATH;
            case 2 -> Step.HOP;
            default -> Step.GIVE_UP;
        };
    }

    /** A physical delivery gets a fresh path, then refuses an unreachable stop without skipping the walk. */
    public Step onFoot(long now, double distance) {
        Step step = travel(now, distance);
        return step == Step.HOP ? Step.GIVE_UP : step;
    }

    /** The walker arrived or changed goals: the watch starts over. */
    public void reset() {
        since = -1;
        best = Double.MAX_VALUE;
        tries = 0;
    }
}
