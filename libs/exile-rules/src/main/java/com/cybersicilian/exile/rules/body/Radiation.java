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

    /** The fraction that gets through {@code solid} ordinary blocks and {@code dense} shielding blocks. */
    public static double transmitted(int solid, int dense) {
        return Math.pow(0.5, Math.max(0, solid) + DENSE_HALVINGS * Math.max(0, dense));
    }

    /** The dose per second from a source of {@code activity} at squared distance {@code distSq}, through the walls. */
    public static double dose(double activity, double distSq, int solid, int dense) {
        if (activity <= 0) return 0;
        return activity / Math.max(1.0, distSq) * transmitted(solid, dense);
    }
}
