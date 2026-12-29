package com.cybersicilian.exile.rules.body;

/**
 * Radiation dose (#875, borrowed from Nuclear Radiation's model): a source of some activity gives a dose that falls
 * with the square of the distance and halves through every block between it and you. Ordinary solid blocks are one
 * halving; dense shielding (lead, concrete, water: {@code #exile_core:radiation_shielding} blocks) is three. Within
 * one block the distance counts as one, so standing on a source is the worst case, not an infinity. Draft numbers
 * (rule 10).
 */
public final class Radiation {
    private Radiation() {}

    /** Halvings through one block of dense shielding (one through any other solid block). */
    public static final int DENSE_HALVINGS = 3;

    /** A Geiger counter's top rate: on top of a fuel port it chatters at one click a tick (#1033). */
    public static final double MAX_CLICKS_PER_SECOND = 20;
    /** Clicks a second per unit of dose: a fuel port's activity (0.03) one block off reaches the top rate. */
    public static final double CLICKS_PER_DOSE = MAX_CLICKS_PER_SECOND / 0.03;

    /** How fast a Geiger counter clicks at a dose per second of {@code dose}: in proportion, up to its top rate. */
    public static double clicksPerSecond(double dose) {
        return dose <= 0 ? 0 : Math.min(MAX_CLICKS_PER_SECOND, dose * CLICKS_PER_DOSE);
    }

    /** The fraction that gets through {@code solid} ordinary blocks and {@code dense} shielding blocks. */
    public static double transmitted(int solid, int dense) {
        return Math.pow(0.5, Math.max(0, solid) + DENSE_HALVINGS * Math.max(0, dense));
    }

    /** A survey must see a real source and at least the attenuation of one dense barrier. */
    public static boolean shielded(double exposed, double measured) {
        return exposed > 0 && measured >= 0 && measured <= exposed * transmitted(0, 1);
    }

    /** The dose per second from a source of {@code activity} at squared distance {@code distSq}, through the walls. */
    public static double dose(double activity, double distSq, int solid, int dense) {
        if (activity <= 0) return 0;
        return activity / Math.max(1.0, distSq) * transmitted(solid, dense);
    }
}
