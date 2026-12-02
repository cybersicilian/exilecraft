package com.cybersicilian.exile_wilderness.geo;

/**
 * The seeded hash every piece of world layout shares (rings, cells, regions, names): a pure function of the world
 * seed and integer coordinates, so positions and names need no saved state and are the same on every run.
 * The ring layout's cells (SphereCells) use it too, and tools/ring_map.py mirrors it bit for bit.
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

    /** Smooth value noise in [0, 1) at (x, z), in lattice units: one seeded value per integer point, eased between. */
    public static double noise(long seed, double x, double z, int salt) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double tx = ease(x - x0);
        double tz = ease(z - z0);
        double a = lerp(unit(hash(seed, x0, z0, salt)), unit(hash(seed, x0 + 1, z0, salt)), tx);
        double b = lerp(unit(hash(seed, x0, z0 + 1, salt)), unit(hash(seed, x0 + 1, z0 + 1, salt)), tx);
        return lerp(a, b, tz);
    }

    /**
     * The hash of a 3D lattice point: {@link #hash} with y folded into the seed. Cells and fields laid on the ball
     * (docs/globe.md § Generated on the sphere) use it; ring_map.py has the same bits.
     */
    public static long hash3(long seed, int x, int y, int z, int salt) {
        return hash(seed ^ (y * 0xD6E8FEB86659FD93L), x, z, salt);
    }

    /** Smooth value noise in [0, 1) at (x, y, z), in lattice units: the 3D {@link #noise}, for fields on the ball. */
    public static double noise3(long seed, double x, double y, double z, int salt) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        int z0 = (int) Math.floor(z);
        double tx = ease(x - x0);
        double ty = ease(y - y0);
        double tz = ease(z - z0);
        return lerp(plane(seed, x0, y0, z0, tx, ty, salt), plane(seed, x0, y0, z0 + 1, tx, ty, salt), tz);
    }

    /** One z-plane of noise3: the four corners at z eased in x, then in y. */
    private static double plane(long seed, int x0, int y0, int z, double tx, double ty, int salt) {
        double a = lerp(unit(hash3(seed, x0, y0, z, salt)), unit(hash3(seed, x0 + 1, y0, z, salt)), tx);
        double b = lerp(unit(hash3(seed, x0, y0 + 1, z, salt)), unit(hash3(seed, x0 + 1, y0 + 1, z, salt)), tx);
        return lerp(a, b, ty);
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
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
