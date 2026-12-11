package com.cybersicilian.exile.rules.stealth;

/**
 * The stealth eye (Ian, 2026-12-11: "a bit more of a skyrim-esque stealth detector"): while the player crouches, a
 * small eye over the crosshair says how close they are to being noticed. Closed is Hidden, half open is Caution
 * (someone half sees them, or a hostile is turning to look), wide open is Detected (plainly seen, or hunted). No words
 * or numbers: the eye's lids are the whole gauge.
 *
 * <p>The level comes from the watchers round the player: the most any notices them ({@link Notice}), a hostile's
 * growing alertness ({@link Alert}) counted up to the line of {@link Notice#SEEN}, and 1 for one already hunting them.
 * Pure: no Minecraft classes.
 */
public final class StealthEye {
    private StealthEye() {}

    /** Below this the eye stays shut: Hidden. */
    public static final double HIDDEN = 0.15;
    /** How far the lids part at the first hint of Caution, and how far at its last, before Detected opens them wide. */
    public static final double CAUTION_OPEN = 0.25, CAUTION_WIDE = 0.65;

    public enum State { HIDDEN, CAUTION, DETECTED }

    /**
     * One watcher's share of the eye, 0..1: 1 when it hunts the player; else the more of how well it notices them and
     * its alertness (0..1, a hostile's, 0 for others) scaled so that "spotted" lands on {@link Notice#SEEN}.
     */
    public static double watcher(double noticed, double alertness, boolean hunting) {
        if (hunting) return 1;
        return Notice.clamp01(Math.max(noticed, Notice.clamp01(alertness) * Notice.SEEN));
    }

    public static State state(double level) {
        if (level >= Notice.SEEN) return State.DETECTED;
        return level >= HIDDEN ? State.CAUTION : State.HIDDEN;
    }

    /** How far the eye's lids part for {@code level}: 0 shut, {@link #CAUTION_OPEN} to {@link #CAUTION_WIDE}, then 1. */
    public static double openness(double level) {
        return switch (state(level)) {
            case HIDDEN -> 0;
            case CAUTION -> CAUTION_OPEN + (CAUTION_WIDE - CAUTION_OPEN) * (level - HIDDEN) / (Notice.SEEN - HIDDEN);
            case DETECTED -> 1;
        };
    }
}
