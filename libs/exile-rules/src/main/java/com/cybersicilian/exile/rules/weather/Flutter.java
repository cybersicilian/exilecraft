package com.cybersicilian.exile.rules.weather;

/**
 * How a flag's cloth moves in the wind. The cloth is a strip of columns from the pole to the free end; a wave runs out
 * along it, and the wind's strength sets how fast the wave runs, how far it swings and how much the free end sags.
 * Nothing here knows about blocks or rendering: lengths are in whatever unit the caller asks for.
 */
public final class Flutter {
    /** A flag never hangs quite dead, and no gale whips it past {@link #MOST}. */
    public static final double LEAST = 0.2, MOST = 1.5;
    /** Floats written per column edge by {@link #cloth}: along, across, sag, angle (radians). */
    public static final int STRIDE = 4;
    /** Waves between the pole and the free end, in radians: a little under one whole wave. */
    private static final double WAVE = 5.5;
    /** The share of the wind that reaches cloth under a roof, where no sky light falls. */
    private static final double INDOORS = 0.35;
    private static final double SAG = 0.22;

    private Flutter() {}

    /** The wind at the cloth as a strength between {@link #LEAST} and {@link #MOST}; 1 is a strong breeze. */
    public static double strength(double wind) { return Math.clamp(wind, LEAST, MOST); }

    /** The share of the wind felt with this much sky light (0 to 15). */
    public static double shelter(int skyLight) { return INDOORS + (1 - INDOORS) * Math.clamp(skyLight, 0, 15) / 15.0; }

    /** How far the wave runs in a tick, in radians: a lap in about three seconds when calm, one in a gale. */
    public static double speed(double strength) { return 0.06 + 0.2 * strength; }

    /**
     * Writes the cloth's {@code columns + 1} edges, {@link #STRIDE} floats each, into {@code out}. The first edge is at
     * the pole and never moves; every column keeps its length, so the cloth bends and does not stretch.
     */
    public static void cloth(float[] out, int columns, double length, double strength, double phase) {
        double step = length / columns, root = 3 + 6 * strength, tip = 12 + 16 * strength;
        double slack = Math.max(0, 1 - strength), along = 0, across = 0;
        for (int i = 0; i <= columns; i++) {
            double t = (double) i / columns;
            // a column leans by the wave at its inner edge; the last edge repeats its column's lean
            double at = (double) Math.min(i, columns - 1) / columns;
            double angle = Math.toRadians((root + tip * at) * Math.sin(WAVE * at - phase));
            int o = i * STRIDE;
            out[o] = (float) along;
            out[o + 1] = (float) across;
            out[o + 2] = (float) (SAG * length * slack * slack * t * t);
            out[o + 3] = (float) angle;
            along += step * Math.cos(angle);
            across += step * Math.sin(angle);
        }
    }
}
