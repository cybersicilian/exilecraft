package com.cybersicilian.exile.rules;

/** Timing and aim between two playable endpoints. A trained level only changes the tolerance.
 * Choose positive windows that survive input sampling, and measure on the authoritative clock. */
public final class Technique {
    private Technique() {}

    /** A required hold may shrink with practice, or the time allowed to react may grow. */
    public static int ticks(int level, int first, int practiced) {
        if (first < 1 || practiced < 1) throw new IllegalArgumentException("a usable beat needs at least one tick");
        return first + (int) Math.round((practiced - first) * FlatBonus.scale(level));
    }

    /** Minimum facing dot for a symmetric cone. A direct hit always fits. */
    public static double facing(int level, double firstDegrees, double practicedDegrees) {
        if (!(0 < firstDegrees && firstDegrees <= practicedDegrees && practicedDegrees <= 180))
            throw new IllegalArgumentException("bad aim cone");
        double halfAngle = firstDegrees + (practicedDegrees - firstDegrees) * FlatBonus.scale(level);
        return Math.cos(Math.toRadians(halfAngle));
    }
}
