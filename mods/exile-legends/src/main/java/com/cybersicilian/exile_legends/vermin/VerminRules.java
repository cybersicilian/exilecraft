package com.cybersicilian.exile_legends.vermin;

/**
 * Vermin and the food chain (Living world idea 10), as pure rules. Rats come to open food and garbage near players;
 * cats and traps keep them down. Wolves follow the herds: where players have thinned a region's animals, wolves come
 * down to its farms for a while. No Minecraft types.
 */
public final class VerminRules {
    private VerminRules() {}

    /** Ticks between checks for one player (30 seconds). */
    public static final int CHECK_TICKS = 600;
    /** Blocks around the player that are looked at for stores and garbage (horizontal; half that vertically). */
    public static final int RADIUS = 10;
    /** Rats near one player, at most. */
    public static final int RAT_CAP = 4;
    /** Food items an open container needs before rats count it as a store worth raiding. */
    public static final int STORE_MIN = 16;
    /** Days a rat's visit ages the food it reaches by. */
    public static final int SPOIL_DAYS = 2;
    /** Chance a rat's bite gives food poisoning. */
    public static final double BITE_SICKNESS = 0.25;

    /**
     * How strongly a place draws rats, 0 to 1: open stores count by the food in them, garbage blocks and food left on
     * the ground count most, since nothing covers them.
     */
    public static double attraction(int foodInOpenStores, int garbageBlocks, int foodOnGround) {
        double a = Math.max(0, foodInOpenStores - STORE_MIN + 1) * 0.004 + garbageBlocks * 0.08 + foodOnGround * 0.02;
        return Math.min(1.0, a);
    }

    /** The chance one check brings a rat: more at night, far less with cats about or traps set. */
    public static double spawnChance(double attraction, int ratsNear, int traps, int cats, boolean night) {
        if (attraction <= 0 || ratsNear >= RAT_CAP) return 0;
        double c = 0.5 * attraction * (night ? 1.5 : 1.0);
        c /= 1.0 + cats * 2.0;
        c /= 1.0 + traps * 0.75;
        return Math.min(0.6, c);
    }

    // --- predators follow herds ---------------------------------------------------------------------------------

    /** Region size for herd tracking: 512 blocks a side. */
    public static final int REGION_SHIFT = 9;
    /** Herd animals killed (decaying) in a region before the wolves come. */
    public static final double KILLS_FOR_WOLVES = 12;
    /** Kill count halves every this many days. */
    public static final double HALF_LIFE_DAYS = 3;
    /** How long wolves keep coming once a region's herds are thinned. */
    public static final int HUNGRY_DAYS = 5;
    public static final int WOLF_CAP = 3;

    public static long region(int blockX, int blockZ) {
        return ((long) (blockX >> REGION_SHIFT) << 32) ^ ((blockZ >> REGION_SHIFT) & 0xFFFFFFFFL);
    }

    /** One region's herd pressure. */
    public static final class Herd {
        public double kills;
        public long lastDay;
        public long hungryUntil = Long.MIN_VALUE;

        void decay(long day) {
            if (day > lastDay) kills *= Math.pow(0.5, (day - lastDay) / HALF_LIFE_DAYS);
            lastDay = Math.max(lastDay, day);
        }

        /** Counts one herd animal killed; returns true when this kill starts a hungry spell. */
        public boolean addKill(long day) {
            decay(day);
            kills += 1;
            if (kills >= KILLS_FOR_WOLVES && !hungry(day)) {
                hungryUntil = day + HUNGRY_DAYS;
                kills = 0;
                return true;
            }
            return false;
        }

        public boolean hungry(long day) {
            return day < hungryUntil;
        }

        /** True when nothing is left worth saving. */
        public boolean idle(long day) {
            decay(day);
            return kills < 0.5 && !hungry(day);
        }
    }

    /** The chance one check brings a small pack to the farms near a player. */
    public static double wolfChance(boolean hungry, boolean nearFarm, int wolvesNear, boolean night) {
        if (!hungry || !nearFarm || wolvesNear >= WOLF_CAP) return 0;
        return night ? 0.25 : 0.08;
    }
}
