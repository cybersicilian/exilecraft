package com.cybersicilian.exile_wilderness.world.rings;

/**
 * The disc's edge (Ian, 2026-12-01: a disc, built circular): which columns and chunks lie outside a circle of a given
 * radius round (0, 0). A column is inside when its centre is within the radius: (x + 1/2)^2 + (z + 1/2)^2 <= r^2. A
 * chunk is void when every column is outside, cut when some are, whole when none are. Plain ints, no Minecraft
 * types, so it is tested without a game. A radius of 0 or less means no edge.
 */
public final class VoidEdge {
    private VoidEdge() {
    }

    /** True when the column's centre lies outside the disc. */
    public static boolean columnOutside(int radius, int x, int z) {
        if (radius <= 0) {
            return false;
        }
        double cx = x + 0.5;
        double cz = z + 0.5;
        return cx * cx + cz * cz > (double) radius * radius;
    }

    /** True when every column of chunk (chunkX, chunkZ) is outside the disc. */
    public static boolean outside(int radius, int chunkX, int chunkZ) {
        return radius > 0 && columnOutside(radius, nearest(chunkX), nearest(chunkZ));
    }

    /** True when the disc's edge runs through the chunk: some columns inside, some outside. */
    public static boolean cut(int radius, int chunkX, int chunkZ) {
        return radius > 0 && !outside(radius, chunkX, chunkZ)
                && columnOutside(radius, farthest(chunkX), farthest(chunkZ));
    }

    /** The chunk's column nearest the centre on one axis (0 when the chunk spans it). */
    private static int nearest(int chunk) {
        int min = chunk << 4;
        int max = min + 15;
        if (min > 0) {
            return min;
        }
        return max < 0 ? max : 0;
    }

    /** The chunk's column farthest from the centre on one axis. */
    private static int farthest(int chunk) {
        int min = chunk << 4;
        int max = min + 15;
        return Math.abs(min + 0.5) > Math.abs(max + 0.5) ? min : max;
    }
}
