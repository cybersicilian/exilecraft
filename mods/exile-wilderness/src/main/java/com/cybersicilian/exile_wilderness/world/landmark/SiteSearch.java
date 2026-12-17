package com.cybersicilian.exile_wilderness.world.landmark;

/**
 * Where in its chunk a landmark stands: the 5 x 5 probe grid (12 blocks apart round the chunk's middle) that
 * {@link LandmarkStructure} scores, as a pure function of two height reads, so it can be tested without a world.
 *
 * <p>Each height read is a noise-column scan in a real world (the costliest part of a landmark's start), so the
 * search reads only what can change the answer, and picks exactly the spot the plain search would:
 * <ul>
 *   <li>the ground and the surface at every spot first (one scan of the column answers both, {@code BaseHeights});</li>
 *   <li>then, when the caller has a say ({@link Stands}: the landmark's biomes), nothing more where no spot could
 *   hold the start: whichever spot won, it would be refused;</li>
 *   <li>the slope last (up to eight more columns a spot), from the best spot down and stopping at the first that
 *   passes, so no spot that would lose to it is ever measured; the centre sample is skipped (it is the ground height
 *   already read), and a spot is dropped at its first sample past the limit.</li>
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

    /** Whether the start would be let stand on a spot: the test its placement makes in the end, asked early. */
    @FunctionalInterface
    public interface Stands {
        boolean at(int x, int floor, int surface, int z);
    }

    /** The dry enough spots round a chunk's middle, in probe order, with their scores. */
    public static final class Spots {
        private final int[] x = new int[SPOTS], z = new int[SPOTS], floor = new int[SPOTS], surface = new int[SPOTS], score = new int[SPOTS];
        private int n;

        /** Whether any of them could hold the start; when none could, no {@link #best} would be kept. */
        public boolean any(Stands stands) {
            for (int i = 0; i < n; i++) {
                if (stands.at(x[i], floor[i], surface[i], z[i])) {
                    return true;
                }
            }
            return false;
        }

        /** The best of them whose footprint is level enough, or null. Spends the spots: ask once. */
        public Site best(int maxSlope, int reach, Ground ground) {
            for (int left = n; left > 0; left--) {
                int top = -1;
                for (int i = 0; i < n; i++) {
                    if (score[i] != SPENT && (top < 0 || score[i] > score[top])) {
                        top = i; // the first of equals, in probe order
                    }
                }
                if (maxSlope == 0 || flatEnough(ground, x[top], z[top], reach, floor[top], maxSlope)) {
                    return new Site(x[top], surface[top], z[top]);
                }
                score[top] = SPENT;
            }
            return null;
        }
    }

    private static final int SPOTS = (2 * RANGE + 1) * (2 * RANGE + 1);
    /** Below any score a height can give. */
    private static final int SPENT = Integer.MIN_VALUE;

    /**
     * The best spot round (midX, midZ), or null where every probe is too wet or too steep. wetDepth: how deep water
     * may stand over the ground (0: dry only; above 0, the shallowest spot wins, then the highest). maxSlope: how far
     * the ground at the footprint's corners and edges (reach blocks out) may stray from the centre (0: any).
     */
    public static Site find(int midX, int midZ, int wetDepth, int maxSlope, int reach, Ground ground) {
        return spots(midX, midZ, wetDepth, ground).best(maxSlope, reach, ground);
    }

    /** Every spot round (midX, midZ) with no more than wetDepth of water over it, scored; slopes not yet read. */
    public static Spots spots(int midX, int midZ, int wetDepth, Ground ground) {
        Spots out = new Spots();
        for (int dx = -RANGE; dx <= RANGE; dx++) {
            for (int dz = -RANGE; dz <= RANGE; dz++) {
                int x = midX + dx * STEP;
                int z = midZ + dz * STEP;
                int y = ground.floor(x, z);
                int surface = ground.surface(x, z);
                int wet = surface - y;
                if (wet > wetDepth) {
                    continue; // deeper water above the ground here than this kind stands in
                }
                int i = out.n++;
                out.x[i] = x;
                out.z[i] = z;
                out.floor[i] = y;
                out.surface[i] = surface;
                // A kind that stands in water is built on the water's surface (its stilts reach down); prefer the
                // shallowest spot for it, and the highest for the rest.
                out.score[i] = wetDepth > 0 ? -wet * 64 + y : y;
            }
        }
        return out;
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
