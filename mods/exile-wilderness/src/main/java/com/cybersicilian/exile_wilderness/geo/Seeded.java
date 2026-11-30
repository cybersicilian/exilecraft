package com.cybersicilian.exile_wilderness.geo;

/**
 * The seeded hash every piece of world layout shares (rings, cells, regions, names): a pure function of the world
 * seed and integer coordinates, so positions and names need no saved state and are the same on every run.
 * Identical to RingLayout's, so a region and the ring cell it sits on agree.
 */
public final class Seeded {
    private Seeded() {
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

    /** A further hash of a hash: for drawing several independent choices from one key. */
    public static long mix(long h, int salt) {
        return hash(h, salt, ~salt, 0x2C1B);
    }

    /** A hash as a double in [0, 1). */
    public static double unit(long h) {
        return (h >>> 11) * 0x1.0p-53;
    }

    /** A hash as an index in [0, n). */
    public static int index(long h, int n) {
        return (int) Math.floorMod(h, (long) n);
    }

    public static long pack(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    public static int unpackX(long key) {
        return (int) (key >> 32);
    }

    public static int unpackZ(long key) {
        return (int) key;
    }
}
