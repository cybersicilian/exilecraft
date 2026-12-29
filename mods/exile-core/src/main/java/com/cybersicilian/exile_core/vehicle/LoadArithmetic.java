package com.cybersicilian.exile_core.vehicle;

/** Exact admission arithmetic for the fixed weights in {@link Loads}. */
final class LoadArithmetic {
    // 320 is divisible by 10, 16 and 64, the denominators of all supported weights.
    static final int UNITS = 320;

    private LoadArithmetic() {}

    static int units(float weight) {
        return Math.round(weight * UNITS);
    }

    static int room(long used, float capacity, int each) {
        if (each <= 0) return 0;
        double free = (double) capacity * UNITS - used;
        if (free < each) return 0;
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(free / each));
    }
}
