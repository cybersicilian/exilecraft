package com.cybersicilian.exile.rules.wild;

/**
 * How animals keep together, rest and take fright (#2722, docs/natural-movement.md). Kin are creatures of the same kind
 * within {@link #KIN_RADIUS}. One that has drifted more than {@link #DRIFT} blocks from its kin's middle strolls back
 * toward them; otherwise it grazes on short steps. Outside its waking hours (night for most, day for the nocturnal) it
 * rests, standing and looking about, and strolls only one time in {@link #RESTLESS}. A struck animal flees up to
 * {@link #FLEE_RADIUS} blocks away from what struck it, and kin within {@link #ALARM_RADIUS} take fright and flee with
 * it for {@link #ALARM_TICKS}.
 *
 * <p>Pure: no Minecraft classes.
 */
public final class Herd {
    /** Blocks within which creatures of a kind count as one herd. */
    public static final double KIN_RADIUS = 16;
    /** Blocks from the herd's middle past which a stroll turns back toward it. */
    public static final double DRIFT = 8;
    /** The stroll's reach while grazing among kin, and alone; vanilla's is 10. */
    public static final int GRAZE_STEP = 6, ROAM_STEP = 10;
    /** A resting animal strolls one time in this many it would have. */
    public static final int RESTLESS = 5;
    /** How far a frightened animal runs, and how far its fright spreads. */
    public static final int FLEE_RADIUS = 16;
    public static final double ALARM_RADIUS = 12;
    /** How long kin stay frightened: five seconds, as long as vanilla remembers a blow. */
    public static final int ALARM_TICKS = 100;

    private Herd() {}

    /** Whether one {@code distance} blocks from its kin's middle should stroll back toward them. */
    public static boolean drifted(double distance, int kin) {
        return kin > 0 && distance > DRIFT;
    }

    /** How far a stroll reaches: shorter among kin. */
    public static int step(int kin) {
        return kin > 0 ? GRAZE_STEP : ROAM_STEP;
    }

    /** Whether the animal is outside its waking hours. */
    public static boolean resting(boolean night, boolean nocturnal) {
        return night != nocturnal;
    }

    /** Whether a resting animal strolls anyway, given a roll in {@code 0..RESTLESS-1}. */
    public static boolean stirs(int roll) {
        return roll == 0;
    }
}
