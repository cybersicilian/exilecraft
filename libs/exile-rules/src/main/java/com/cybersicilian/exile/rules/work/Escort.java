package com.cybersicilian.exile.rules.work;

/**
 * A townsperson hired to lead someone to a place and walk home (#2764, a cavern town's Delve Guide walking you to the
 * way down; docs/cavern-towns.md § Delve). Plain states, one step a second: the guide <b>leads</b> toward the spot,
 * <b>waits</b> when you fall behind and goes on when you catch up, says <b>there</b> when you both stand at it, or
 * <b>stops</b> where they can get no closer, and after a pause walks <b>home</b>. Left alone too long (you went another
 * way, or logged off) they give up and go home. Pure rule, no Minecraft: distances in blocks, time in steps.
 */
public final class Escort {
    /** What the guide is doing, each one line the guide says once when it starts. */
    public enum State {
        LEAD, WAIT, THERE, STOPPED, HOME;

        /** Still on the job: the guide answers to the walk, not to their town. */
        public boolean walking() {
            return this != HOME;
        }
    }

    /** Farther than this behind them, the guide stops and waits. */
    public static final double WAIT_AT = 12;
    /** Closer than this, the guide goes on. */
    public static final double RESUME = 6;
    /** The guide within this of the spot, with you within {@link #WITH} of them: you are there. */
    public static final double THERE_AT = 4, WITH = 8;
    /** Farther than this from the guide counts as gone; gone for {@link #LOST_FOR} steps ends the walk. */
    public static final double LOST = 64;
    public static final int LOST_FOR = 60;
    /** Steps with no block of headway while leading before the guide calls it: no way through. */
    public static final int STUCK_FOR = 20;
    /** Steps the guide stays at the spot (or where they stopped) before they walk home. */
    public static final int PAUSE = 10;

    private Escort() {
    }

    /**
     * One walk: its state, steps spent in it, steps without headway, the guide's distance from the spot when they last
     * made a block of headway, and steps the employer has been gone.
     */
    public record Walk(State state, int steps, int stuck, double best, int away) {
        /** A walk just begun, {@code toGoal} blocks from the spot. */
        public static Walk start(double toGoal) {
            return new Walk(State.LEAD, 0, 0, toGoal, 0);
        }
    }

    /**
     * The next step of {@code w}: {@code guideToGoal} is how far the guide stands from the spot, {@code playerToGuide}
     * how far their employer is from them ({@link Double#POSITIVE_INFINITY} when not here).
     */
    public static Walk step(Walk w, double guideToGoal, double playerToGuide) {
        if (w.state() == State.HOME) return w;
        int away = playerToGuide > LOST ? w.away() + 1 : 0;
        if (away >= LOST_FOR) return new Walk(State.HOME, 0, 0, w.best(), away);
        if (w.state() == State.THERE || w.state() == State.STOPPED) {
            return w.steps() + 1 >= PAUSE ? new Walk(State.HOME, 0, 0, w.best(), away)
                    : new Walk(w.state(), w.steps() + 1, 0, w.best(), away);
        }
        if (guideToGoal <= THERE_AT && playerToGuide <= WITH) return new Walk(State.THERE, 0, 0, guideToGoal, away);
        if (w.state() == State.WAIT) {
            return playerToGuide <= RESUME ? new Walk(State.LEAD, 0, 0, guideToGoal, away)
                    : new Walk(State.WAIT, w.steps() + 1, 0, w.best(), away);
        }
        if (playerToGuide > WAIT_AT) return new Walk(State.WAIT, 0, 0, w.best(), away);
        // Headway is a whole block nearer than the last mark; the mark moves only then, so a slow walk is not stuck.
        boolean headway = guideToGoal < w.best() - 1;
        int stuck = headway ? 0 : w.stuck() + 1;
        double mark = headway ? guideToGoal : w.best();
        if (stuck >= STUCK_FOR) return new Walk(State.STOPPED, 0, 0, mark, away);
        return new Walk(State.LEAD, w.steps() + 1, stuck, mark, away);
    }
}
