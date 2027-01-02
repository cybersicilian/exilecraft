package com.cybersicilian.exile.rules;

/**
 * Deterministic sight displacement. The HUD projects these slopes onto the screen and the server
 * adds them to the direction of travel. Every cycle includes a still interval at every skill level.
 */
public final class AimSpread {
    public static final double NOVICE = 6.0;
    public static final int STEADY = 60;
    public static final double ON_THE_MOVE = 8.0;
    public static final int PERIOD = 60;
    public static final int REST = 12;

    /** Components in the shooter's right and up directions per unit forward. */
    public record Offset(double right, double up) {
        public static final Offset CENTRE = new Offset(0, 0);
    }

    private AimSpread() {}

    /** The spread (degrees) at a skill level: {@link #NOVICE} at level 1, falling to 0 at {@link #STEADY}. */
    public static double degrees(int level) {
        if (level >= STEADY) return 0;
        double left = 1 - (Math.max(1, level) - 1) / (double) (STEADY - 1);
        return NOVICE * left * left;
    }

    /** Use world game time on both sides. A smooth stop at centre leaves room for input latency. */
    public static Offset sight(double degrees, long time, int shooter) {
        int tick = Math.floorMod(time + shooter * 17L, PERIOD);
        if (tick < REST || degrees <= 0) return Offset.CENTRE;
        double phase = (tick - REST + .5) / (PERIOD - REST);
        double envelope = Math.sin(Math.PI * phase);
        double distance = Math.tan(Math.toRadians(degrees)) * envelope * envelope;
        double turn = phase * 2 * Math.PI;
        return new Offset(distance * Math.sin(turn * 2), .55 * distance * Math.cos(turn));
    }
}
