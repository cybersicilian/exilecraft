package com.cybersicilian.exile.rules.body;

/** Pressure below a continuous sea: the old Deep's ten-block bands through the seam,
 * then slower bands for a sea more than a thousand blocks deep. Depths are inclusive. */
public final class Pressure {
    private Pressure() {}

    public static int bands(int depth) {
        if (depth < 24) return 0;
        if (depth < 94) return 1 + (depth - 24) / 10;
        return 8 + (depth - 94) / 100;
    }

    /** A rating is an inclusive depth; zero or a leak never protects. */
    public static boolean sealed(int depth, int rating, boolean leaking) {
        return rating > 0 && depth <= rating && !leaking;
    }
}
