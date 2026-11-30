package com.cybersicilian.exile.rules.motion;

/**
 * The timing of a swing: how far along it is, and how it eases. A swing runs from its old resting place (0) to its new
 * one (1) over a set number of ticks. The ease is symmetric ({@code ease(1 - t) == 1 - ease(t)}), so a panel turned
 * back mid-swing can start its return swing at {@link #reversed} and carry on from the same angle without a jump.
 */
public final class SwingTiming {
    private SwingTiming() {}

    /** Progress (0 to 1) after {@code elapsedTicks} of a swing lasting {@code durationTicks} that began at {@code start}. */
    public static double progress(double elapsedTicks, double durationTicks, double start) {
        if (durationTicks <= 0) return 1;
        return clamp(start + elapsedTicks / durationTicks);
    }

    /** Where a swing back the other way begins when this one is at {@code progress}: the same angle, seen from the far end. */
    public static double reversed(double progress) {
        return 1 - clamp(progress);
    }

    /** Cubic ease in and out: a panel gathers speed off its rest and slows into the next. */
    public static double ease(double t) {
        t = clamp(t);
        return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
    }

    static double clamp(double t) {
        return t < 0 ? 0 : t > 1 ? 1 : t;
    }
}
