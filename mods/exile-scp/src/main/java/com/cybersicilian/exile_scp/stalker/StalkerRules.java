package com.cybersicilian.exile_scp.stalker;

/**
 * EX-006 Stalker's numbers and its two pure judgements (lit ground, being watched), in one place for the entity, the
 * bestiary line and the tests.
 */
public final class StalkerRules {
    private StalkerRules() {}

    public static final float WIDTH = 0.6F;
    public static final float HEIGHT = 2.2F;
    public static final double HEALTH = 26.0;
    public static final double SPEED = 0.3;
    /** The blow it lands from behind, in the dark. */
    public static final double STRIKE = 6.0;
    /** How far it follows prey. */
    public static final double SIGHT = 40.0;
    /** How far off it keeps while its prey stands in light or looks its way. */
    public static final double KEEP_OFF = 10.0;
    /** Block light at or above this is lit ground: it never stays on it, and prey standing on it is never struck. */
    public static final int LIT = 8;
    /** How squarely prey must look at it to count as watching (cosine of the angle off the look). */
    public static final double WATCH_COS = 0.9;
    /** Ticks of being watched before it slips away into the dark. */
    public static final int WATCHED_TICKS = 20;
    /** How far it looks for dark ground to slip into, and how many tries. */
    public static final int SLIP_RANGE = 16, SLIP_TRIES = 24;
    /** Ticks it hangs back after a strike. */
    public static final int AFTER_STRIKE = 100;
    /** Natural spawns: below this height, in the dark. */
    public static final int MAX_SPAWN_Y = 40;

    /** Whether ground with this block light keeps it off. */
    public static boolean lit(int blockLight) {
        return blockLight >= LIT;
    }

    /**
     * Whether prey looking along {@code (lx, ly, lz)} (a unit vector) watches something {@code (dx, dy, dz)} away from
     * its eyes.
     */
    public static boolean watched(double lx, double ly, double lz, double dx, double dy, double dz) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-6) return true;
        return (lx * dx + ly * dy + lz * dz) / len >= WATCH_COS;
    }
}
