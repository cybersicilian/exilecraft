package com.cybersicilian.exile_wilderness.world.landmark;

/**
 * Where in its chunk a landmark stands: the 5 x 5 probe grid (12 blocks apart round the chunk's middle) that
 * {@link LandmarkStructure} scores, as a pure function of two height reads, so it can be tested without a world.
 *
 * <p>Each height read is a noise-column scan in a real world (the costliest part of a landmark's start), so the
 * search reads only what can change the answer, and picks exactly the spot the plain search would:
 * <ul>
 *   <li>the ground (floor) height first: a spot's score is never above its ground height (water over the ground
 *   only lowers it), so a spot whose ground is no higher than the best score so far cannot win and pays for
 *   nothing more;</li>
 *   <li>the surface (water top) only for a spot that could still win;</li>
 *   <li>the slope last, the centre sample skipped (it is the ground height already read) and stopping at the first
 *   sample past the limit.</li>
 * </ul>
 * Ties keep the first spot in probe order, as before.
 */
public final class SiteSearch {
    /** Probes run -RANGE..RANGE on each axis, STEP blocks apart. */
    static final int RANGE = 2;
    static final int STEP = 12;

    private SiteSearch() {
    }

    /** The two heightmaps a probe reads (OCEAN_FLOOR_WG and WORLD_SURFACE_WG, first occupied block). */
    public interface Ground {
        /** The highest block that blocks motion: the ground, under any water. */
        int floor(int x, int z);

        /** The highest block that isn't air: the water's top where water stands, else the ground. */
        int surface(int x, int z);
    }

    /** The chosen spot: block x and z, and the surface height there (the landmark's origin is one above it). */
    public record Site(int x, int surface, int z) {
    }

    /**
     * The best spot round (midX, midZ), or null where every probe is too wet or too steep. wetDepth: how deep water
     * may stand over the ground (0: dry only; above 0, the shallowest spot wins, then the highest). maxSlope: how far
     * the ground at the footprint's corners and edges (reach blocks out) may stray from the centre (0: any).
     */
    public static Site find(int midX, int midZ, int wetDepth, int maxSlope, int reach, Ground ground) {
        Site best = null;
        int bestScore = Integer.MIN_VALUE;
        for (int dx = -RANGE; dx <= RANGE; dx++) {
            for (int dz = -RANGE; dz <= RANGE; dz++) {
                int x = midX + dx * STEP;
                int z = midZ + dz * STEP;
                int y = ground.floor(x, z);
                if (y <= bestScore) {
                    continue; // its score is at most y: it cannot beat the best so far
                }
                int surface = ground.surface(x, z);
                int wet = surface - y;
                if (wet > wetDepth) {
                    continue; // deeper water above the ground here than this kind stands in
                }
                // A kind that stands in water is built on the water's surface (its stilts reach down); prefer the
                // shallowest spot for it, and the highest for the rest.
                int score = wetDepth > 0 ? -wet * 64 + y : y;
                if (score > bestScore && (maxSlope == 0 || flatEnough(ground, x, z, reach, y, maxSlope))) {
                    bestScore = score;
                    best = new Site(x, surface, z);
                }
            }
        }
        return best;
    }

    /** Whether the ground at the footprint's corners and edges stays within maxSlope of the centre's height y. */
    static boolean flatEnough(Ground ground, int x, int z, int reach, int y, int maxSlope) {
        // Corners first: on a slope they stray furthest, so a steep spot is turned away on the first read or two.
        for (int i = 0; i < 8; i++) {
            int h = ground.floor(x + RING_X[i] * reach, z + RING_Z[i] * reach);
            if (Math.abs(h - y) > maxSlope) {
                return false;
            }
        }
        return true;
    }

    private static final int[] RING_X = {-1, 1, -1, 1, -1, 1, 0, 0};
    private static final int[] RING_Z = {-1, 1, 1, -1, 0, 0, -1, 1};
}
