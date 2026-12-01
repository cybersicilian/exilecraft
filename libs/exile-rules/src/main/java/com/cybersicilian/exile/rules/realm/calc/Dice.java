package com.cybersicilian.exile.rules.realm.calc;

/**
 * All the realm layer's chance: a counter hash of (seed, turn, step, subject, salt), never a sequential RNG, so adding
 * a step or a subject never reshuffles anyone else's outcome. The mix is Wilderness {@code geo.Seeded.hash}'s, so the
 * two agree; Wilderness can re-point to this one.
 */
public final class Dice {
    private Dice() {
    }

    public static long hash(long seed, int x, int z, int salt) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL) ^ (salt * 0x165667B19E3779F9L);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }

    /** A uniform roll in [0, 1). */
    public static double roll(long seed, int turn, int step, long subject, int salt) {
        long h = hash(seed, turn, step, salt);
        h = hash(h, (int) subject, (int) (subject >>> 32), 0x5EA5);
        return (h >>> 11) * 0x1.0p-53;
    }

    /** A uniform index in [0, n). */
    public static int pick(long seed, int turn, int step, long subject, int salt, int n) {
        return Math.min(n - 1, (int) (roll(seed, turn, step, subject, salt) * n));
    }
}
