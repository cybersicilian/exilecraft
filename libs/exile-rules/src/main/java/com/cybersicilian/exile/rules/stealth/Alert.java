package com.cybersicilian.exile.rules.stealth;

/**
 * How a hostile comes to hunt someone, and gives up (#2722, docs/natural-movement.md): by what it notices
 * ({@link Notice}), not by vanilla's bare line of sight. Plainly seen ({@link Notice#SEEN}) is spotted at once. A
 * fainter notice (a dim figure, steps in the dark) builds alertness over a few seconds; while it builds, the hostile
 * turns to look ({@link #SUSPICIOUS}). Unnoticed, alertness drains. Once hunting, it keeps after its quarry while it
 * still notices it at all, and gives up {@link #LOSE_TICKS} after it last did.
 *
 * <p>Pure: no Minecraft classes.
 */
public final class Alert {
    /** Notice below this counts as nothing. */
    public static final double FAINT = 0.05;
    /** Alertness a second per unit of notice: a notice of 0.25 spots in two seconds. */
    public static final double GAIN = 2.0;
    /** Alertness lost a second while nothing is noticed. */
    public static final double DRAIN = 0.25;
    /** Alertness at which the hostile turns to look. */
    public static final double SUSPICIOUS = 0.3;
    /** Ticks a hunter keeps after a quarry it no longer notices: five seconds. */
    public static final int LOSE_TICKS = 100;
    /** Longest gap between two looks that counts in full, so a long-unwatched pair does not leap. */
    static final double MAX_STEP = 1.0;

    private Alert() {}

    /** Alertness after {@code seconds} noticing at {@code notice}, from {@code alert} (0..1). */
    public static double next(double alert, double notice, double seconds) {
        double dt = Math.max(0, Math.min(MAX_STEP, seconds));
        if (notice >= Notice.SEEN) return 1;
        double a = notice >= FAINT ? alert + GAIN * notice * dt : alert - DRAIN * dt;
        return Notice.clamp01(a);
    }

    /** Whether the hostile has spotted its quarry. */
    public static boolean spotted(double alert) {
        return alert >= 1;
    }

    /** Whether the hostile, not yet hunting, turns to look. */
    public static boolean suspicious(double alert) {
        return alert >= SUSPICIOUS && alert < 1;
    }

    /** Whether a hunter gives up a quarry it last noticed {@code ticksSince} ticks ago. */
    public static boolean lost(long ticksSince) {
        return ticksSince > LOSE_TICKS;
    }
}
