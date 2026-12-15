package com.cybersicilian.exile_wilderness.world.wonder;

/**
 * Where the world's two wonders stand (docs/places: "the feature makes the site"), as pure functions of the seed and
 * the land's height, so a test can read them without a world. Candidates are spread round a ring of the map by the
 * seed; each is judged by a few height reads.
 *
 * <ul>
 *   <li><b>The Mines of Thanok</b> (#2267) go under the highest ground the Hardlands offer: the candidate whose land
 *   stands highest over the whole cavern's roof. Where no range is high enough the roof is lowered to keep
 *   {@link #COVER} blocks of rock over it, so the cavern never breaks the surface.</li>
 *   <li><b>Olsyippius</b> (#2265) goes in the deepest water the Frontier's seas offer: the candidate whose shallowest
 *   sea floor, across the stack and its harbour, is lowest. Where no candidate is all water the deepest one is taken,
 *   and the stack stands on whatever is there.</li>
 * </ul>
 */
public final class SiteSearch {
    /** The Hardlands, a little inside the ring's edges (rings/overworld.json: 5,400 to 7,800). */
    public static final int THANOK_INNER = 5750, THANOK_OUTER = 7450;
    /** The Frontier (3,000 to 5,400). */
    public static final int STACK_INNER = 3300, STACK_OUTER = 5100;
    static final int CANDIDATES = 40;
    /** Rock kept over the cavern's roof. */
    public static final int COVER = 24;
    /** The sea floor at the stack's foot is at most this (17 blocks of water at sea level 63). */
    static final int DEEP = 46;
    /** And at most this anywhere under its harbour. */
    static final int SHOAL = 57;
    /** How far out the harbour's piers reach. */
    static final int HARBOUR = 104;

    private SiteSearch() {
    }

    /** The land's height at a column: the y just above its top solid block (the sea floor under water). */
    @FunctionalInterface
    public interface Ground {
        int floor(int x, int z);
    }

    /** A chosen spot. {@code level}: the cavern's height over its middle for Thanok; the sea floor for the stack. */
    public record Site(int x, int z, int level) {
    }

    /** Candidate i of n on a ring, turned and jittered by the seed. */
    static int[] candidate(long seed, int salt, int i, int n, int inner, int outer) {
        double turn = unit(seed, salt, -1);
        double a = 2 * Math.PI * (i + turn + 0.5 * (unit(seed, salt, i) - 0.5)) / n;
        double r = inner + (outer - inner) * unit(seed, salt + 1, i);
        return new int[] {(int) Math.round(r * Math.cos(a)), (int) Math.round(r * Math.sin(a))};
    }

    /**
     * The cavern's site: {@code fullHeight} is the cavern's height over its middle where the land allows it,
     * {@code minHeight} the least it is cut to, {@code centreY} its middle and {@code radius} its radius. Roof heights
     * follow the cavern's own curve ({@code squareness}).
     */
    public static Site thanok(long seed, Ground ground, int radius, int centreY, int fullHeight, int minHeight,
                              double squareness) {
        Site best = null;
        int bestCover = Integer.MIN_VALUE;
        for (int i = 0; i < CANDIDATES; i++) {
            int[] c = candidate(seed, 2267, i, CANDIDATES, THANOK_INNER, THANOK_OUTER);
            int cover = ground.floor(c[0], c[1]) - (centreY + fullHeight);
            if (cover <= bestCover) {
                continue; // the middle alone cannot beat the best
            }
            for (double share : new double[] {0.55, 0.95}) {
                int roof = centreY + (int) Math.ceil(fullHeight * roof(share, squareness));
                int n = share < 0.6 ? 4 : 8;
                for (int k = 0; k < n && cover > bestCover; k++) {
                    double a = 2 * Math.PI * k / n + (share < 0.6 ? Math.PI / 4 : 0);
                    int h = ground.floor(c[0] + (int) Math.round(radius * share * Math.cos(a)),
                            c[1] + (int) Math.round(radius * share * Math.sin(a)));
                    cover = Math.min(cover, h - roof);
                }
            }
            if (cover > bestCover) {
                bestCover = cover;
                best = new Site(c[0], c[1], Math.clamp(fullHeight - Math.max(0, COVER - cover), minHeight, fullHeight));
            }
        }
        return best;
    }

    /** How high the cavern's roof stands over its middle at {@code share} of its radius out, as a share of its height. */
    public static double roof(double share, double squareness) {
        double h = Math.pow(Math.clamp(share, 0.0, 1.0), squareness);
        return Math.pow(1 - h, 1 / squareness);
    }

    /** The stack's site; a world always has one. */
    public static Site olsyippius(long seed, Ground ground) {
        Site best = null;
        int bestShoal = Integer.MAX_VALUE;
        Site deepest = null;
        for (int i = 0; i < CANDIDATES; i++) {
            int[] c = candidate(seed, 2265, i, CANDIDATES, STACK_INNER, STACK_OUTER);
            int foot = ground.floor(c[0], c[1]);
            if (deepest == null || foot < deepest.level()) {
                deepest = new Site(c[0], c[1], foot);
            }
            if (foot > DEEP || foot >= bestShoal) {
                continue;
            }
            int shoal = foot;
            for (int k = 0; k < 8 && shoal <= SHOAL && shoal < bestShoal; k++) {
                double a = 2 * Math.PI * k / 8;
                shoal = Math.max(shoal, ground.floor(c[0] + (int) Math.round(HARBOUR * Math.cos(a)),
                        c[1] + (int) Math.round(HARBOUR * Math.sin(a))));
            }
            if (shoal <= SHOAL && shoal < bestShoal) {
                bestShoal = shoal;
                best = new Site(c[0], c[1], foot);
            }
        }
        return best != null ? best : deepest;
    }

    /** Whether the stack's site was found in open water (else it is the fallback, and stands on land or a shoal). */
    public static boolean atSea(Site stack) {
        return stack.level() <= DEEP;
    }

    static double unit(long seed, int a, int b) {
        long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }
}
