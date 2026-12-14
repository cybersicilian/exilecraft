package com.cybersicilian.exile_frontier.wilds;

/**
 * The launch that brings a leaping mob down on its mark (#2487, #2654): the speed across and up that, under a living
 * thing's own gravity and drag, cover a flat distance and a rise in a given number of ticks.
 *
 * <p>A mob in the air loses 0.02 of its speed up and 0.09 of its speed across each tick, after it has moved by them.
 * The first tick of a leap from the ground is different: the mob still counts as standing when that tick's drag is
 * taken, so the ground's slip is taken with it (stone: 0.6), and it keeps only 0.546 of its speed across, not 0.91.
 * A launch worked out for air alone lands about a third short of its mark (the first run of the wild and Moon fauna
 * GameTests, 2026-12-14: 5.2 blocks of 8, 5.9 of 9).
 */
public final class LeapArc {
    /** What a mob keeps of its speed up, and of its speed across in the air, each tick ({@code LivingEntity.travel}). */
    private static final double UP_KEPT = 0.98F, ACROSS_KEPT = 0.91F;

    private LeapArc() {
    }

    /** A launch: blocks a tick along the flat line to the mark, and blocks a tick up. */
    public record Launch(double across, double up) {
    }

    /**
     * The launch that covers {@code distance} across and {@code rise} up in {@code flight} ticks under
     * {@code gravity}. {@code slip} is the slip of the block it stands on as it leaps (a block's friction), or 1 when it
     * leaps from the air or off a wall.
     */
    public static Launch to(double distance, double rise, int flight, double gravity, double slip) {
        int ticks = Math.max(2, flight);
        // Up: its speed after k ticks is up * kept^k - gravity * fallen(k), and its height the sum of those.
        double kept = 1.0, fallen = 0.0, keptSum = 0.0, fallenSum = 0.0;
        for (int k = 0; k < ticks; k++) {
            keptSum += kept;
            fallenSum += fallen;
            kept *= UP_KEPT;
            fallen = (fallen + 1.0) * UP_KEPT;
        }
        double up = (rise + gravity * fallenSum) / keptSum;
        // Across: the whole first step, then what the first tick's drag (with the ground's slip) and the air's leave.
        double step = slip * ACROSS_KEPT, steps = 1.0;
        for (int k = 1; k < ticks; k++) {
            steps += step;
            step *= ACROSS_KEPT;
        }
        return new Launch(distance / steps, up);
    }
}
