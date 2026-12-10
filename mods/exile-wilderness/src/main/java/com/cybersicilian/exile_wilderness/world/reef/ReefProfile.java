package com.cybersicilian.exile_wilderness.world.reef;

/** The barrier reef's shape (#1782): how high the sea floor stands by the reef noise n, -1 to 1, seaward negative. */
public final class ReefProfile {
    /** Half-width of the crest, in noise. */
    public static final double CREST = 0.10;
    /** Where the lagoon floor starts to fall away inland, and where it is the natural floor again. */
    static final double LAGOON = 0.55, INLAND = 0.80;
    /** A floor deeper than this under the sea is left alone. */
    static final int DEEPEST = 40;

    private ReefProfile() {
    }

    /** The height of the first water above the floor: never below the natural one, never within two of the surface. */
    public static int top(double n, int sea, int floor) {
        if (floor < sea - DEEPEST || n <= -CREST || n >= INLAND) {
            return floor; // the drop-off, the open sea and the far shore are the sea's own floor
        }
        double depth;
        if (n < CREST) {
            depth = 2 + 3 * Math.abs(n) / CREST;
        } else if (n < LAGOON) {
            depth = 5 + 3 * (n - CREST) / (LAGOON - CREST);
        } else {
            depth = 8 + 32 * (n - LAGOON) / (INLAND - LAGOON);
        }
        return Math.max(floor, sea - (int) Math.round(depth));
    }

    public static boolean crest(double n) {
        return Math.abs(n) < CREST;
    }
}
