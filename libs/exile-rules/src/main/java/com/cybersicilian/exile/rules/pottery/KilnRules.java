package com.cybersicilian.exile.rules.pottery;

/**
 * The built kiln's numbers (design: docs/progression/vanilla-rework.md, section 1). A bigger chamber holds more and,
 * because its walls keep the heat in, needs less fuel for each piece: the fuel need grows as the volume to the
 * three-quarters power while the capacity grows with the volume.
 */
public final class KilnRules {
    private KilnRules() {}

    /** Largest inside along any axis. */
    public static final int MAX_INNER = 5;
    /** Pieces each inside block holds. */
    public static final int PIECES_PER_BLOCK = 16;
    /** Walls keep the heat: a built kiln fires in this share of the pit's time. */
    public static final double TIME_FACTOR = 0.5;

    /** How many pieces a chamber of this inside volume holds. */
    public static int capacity(int volume) {
        return Math.max(0, volume) * PIECES_PER_BLOCK;
    }

    /**
     * The fuel energy a firing needs: the hungriest piece's need ({@code base}, what one pit of it takes) scaled by
     * the chamber. One block inside needs what a pit needs; 27 need under twelve pits' worth for 108 pits' pieces.
     */
    public static int need(int base, int volume) {
        if (base <= 0 || volume <= 0) return 0;
        return (int) Math.ceil(base * Math.pow(volume, 0.75));
    }

    /** How long a firing takes in a built kiln, from the pit's ticks. */
    public static int ticks(int pitTicks) {
        return Math.max(20, (int) Math.round(pitTicks * TIME_FACTOR));
    }

    /** Fuel energy per piece at full load, for the status line and the tests. */
    public static double energyPerPiece(int base, int volume) {
        int cap = capacity(volume);
        return cap == 0 ? 0 : (double) need(base, volume) / cap;
    }
}
