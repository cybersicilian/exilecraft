package com.cybersicilian.exile_scp.carbuncle;

/**
 * EX-001 Carbuncle's numbers and the geometry of its reach, kept apart from the entity so they can be tested.
 * Positions are relative to the mouth: {@code dy} is negative below it.
 */
public final class CarbuncleRules {
    private CarbuncleRules() {}

    /** How far down the tentacle reaches, in blocks. */
    public static final double REACH = 5.0;
    /** The cone's radius at the mouth, and how much it widens per block down. */
    public static final double CONE_BASE = 0.6;
    public static final double CONE_SLOPE = 0.25;
    /** A held target further than this from the mouth tears free. */
    public static final double TEAR_FREE = REACH + 2.0;
    /** How fast a caught target is hauled toward the mouth, blocks per tick (before gravity is cancelled). */
    public static final double LIFT = 0.12;
    /** Damage each second of the hold, and the multiplier once the target is at the mouth. */
    public static final float GRIP_DAMAGE = 1.0F;
    public static final float MOUTH_MULTIPLIER = 2.0F;
    /** Ticks it lets go and can't grab again after being hurt. */
    public static final int STUN_TICKS = 40;
    /** Damage taken from projectiles is multiplied by this: it is weak to ranged attacks. */
    public static final float RANGED_MULTIPLIER = 2.0F;
    /** Only spawns this deep, and in light this dim. */
    public static final int MAX_SPAWN_Y = 40;
    /** How far above a spawn point it looks for a ceiling to grip. */
    public static final int CEILING_SEARCH = 8;
    /** How far up a settled carbuncle, let go from a cage, climbs to find a ceiling to grip. */
    public static final double REGRIP = 4.0;
    /** Anything wider than this is too big to lift. */
    public static final double MAX_PREY_WIDTH = 1.4;

    /** Whether a point (the top of a target) is inside the cone below the mouth. */
    public static boolean inReach(double dx, double dy, double dz) {
        if (dy > 0.25 || dy < -REACH) return false;
        double depth = Math.max(0, -dy);
        double radius = CONE_BASE + CONE_SLOPE * depth;
        return dx * dx + dz * dz <= radius * radius;
    }

    /** Whether a hit from a crouching player who isn't held is the stomp that kills outright. */
    public static boolean isStomp(boolean attackerCrouching, boolean melee, boolean attackerHeld) {
        return attackerCrouching && melee && !attackerHeld;
    }

    /** The grip damage this second, given how far the target is from the mouth. */
    public static float gripDamage(double distanceToMouth) {
        return distanceToMouth < 0.75 ? GRIP_DAMAGE * MOUTH_MULTIPLIER : GRIP_DAMAGE;
    }
}
