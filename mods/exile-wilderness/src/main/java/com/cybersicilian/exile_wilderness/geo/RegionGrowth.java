package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.RegionSites.Site;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * How far a site's claim travels over the land: a cost map from each site over a coarse grid of tiles, grown outward
 * (Dijkstra, 8-neighbour) to a fixed reach. Open ground is cheap and wood, marsh, snow and peaks dearer, with a
 * seeded roughness on top (hedges, scrub, a bad ford) so borders wander even on a plain; going onto or off water
 * costs as much as a long walk, and so does a steep rise, so claims run along valleys and plains and stop at rivers,
 * shores and ridges. Each
 * site's map depends on the seed and the terrain alone (never on who asks), so ownership is pure and the same on
 * every run and thread. Maps and tile probes are cached; the caches only spare work and are dropped when large.
 *
 * <p>On the ball (docs/globe.md § Generated on the sphere) the tiles stay on the map, but a step costs its true
 * length (GlobeMap.stepLen: along the rim the map stretches, so a step there is shorter than it looks) and the reach
 * is great-circle distance. A site near the rim reaches far round it on the map, as far as it would on the ball.
 */
final class RegionGrowth {
    /** Cost of stepping onto or off water, in tiles of plain walking. */
    static final double WATER = 16.0;
    /** A rise of more than this many blocks per block of ground starts to cost. */
    static final double FLAT = 0.15;
    /** Extra tiles of cost per unit of slope past FLAT. */
    static final double STEEP = 20.0;
    /** Ground probes per tile midline: rivers narrower than tile / LINE can slip through. */
    static final int LINE = 6;
    /** Tiles per side of a roughness-noise cell. */
    static final double ROUGH_SCALE = 4.0;
    /** The cheapest going any tile can have (open ground at the bottom of the roughness): bounds must use it. */
    static final double MIN_GOING = 0.5;
    /**
     * On the ball, bound() is shaded this much under the great circle: a path's steps, each measured at its middle,
     * can sum a little under the arc they follow.
     */
    static final double BOUND_SLACK = 0.95;
    /** The shortest a step on the ball counts, in tiles: along the rim near the south pole a map step is next to none. */
    static final double MIN_STEP = 1e-3;
    private static final double DIAGONAL = Math.sqrt(2);
    private static final int TILE_CACHE = 400_000;
    private static final int MAP_CACHE = 2_000;

    private static final int WET = 1;
    private static final int SEA = 2;

    /** A site's cost map: w by h tiles from (ox, oz); infinite past its reach. */
    private record Window(int ox, int oz, int w, int h, float[] cost) {
    }

    private final long seed;
    private final Terrain terrain;
    private final int tile;
    private final int reach;
    private final Ball ball;
    private final Map<Long, Integer> tiles = new ConcurrentHashMap<>();
    private final Map<Long, Window> maps = new ConcurrentHashMap<>();

    /** tile: blocks per grid tile; reach: blocks (on the ball) a site's claim can run before it gives out. */
    RegionGrowth(long seed, Terrain terrain, int tile, int reach, Ball ball) {
        this.seed = seed;
        this.terrain = terrain;
        this.tile = tile;
        this.reach = reach;
        this.ball = ball;
    }

    int tile() {
        return tile;
    }

    int reach() {
        return reach;
    }

    int tileOf(double blocks) {
        return (int) Math.floor(blocks / tile);
    }

    /** Whether the column is water (sites step off it where they can). */
    boolean water(int x, int z) {
        return terrain.ground(x, z).water();
    }

    /** The site's cost to claim tile (tx, tz), already divided by its reach weight; infinite past its reach. */
    double cost(Site s, int tx, int tz) {
        Window m = map(s);
        int i = tx - m.ox();
        int j = tz - m.oz();
        if (i < 0 || j < 0 || i >= m.w() || j >= m.h()) {
            return Double.POSITIVE_INFINITY;
        }
        return m.cost()[i * m.h() + j] / s.weight();
    }

    /** A cheap lower bound on cost: no path is shorter than the great circle (a straight line) over the easiest going. */
    double bound(Site s, int tx, int tz) {
        int sx = tileOf(s.x());
        int sz = tileOf(s.z());
        if (ball.flat()) {
            double dx = tx - sx;
            double dz = tz - sz;
            return Math.sqrt(dx * dx + dz * dz) * MIN_GOING / s.weight();
        }
        double d = ball.dist((sx + 0.5) * tile, (sz + 0.5) * tile, (tx + 0.5) * tile, (tz + 0.5) * tile) / tile;
        return d * BOUND_SLACK * MIN_GOING / s.weight();
    }

    /** The reach in whole tiles. */
    private int radius() {
        return (int) Math.ceil((double) reach / tile);
    }

    private Window map(Site s) {
        long key = spread(s.sx(), s.sz());
        Window m = maps.get(key);
        if (m == null) {
            if (maps.size() > MAP_CACHE) {
                maps.clear();
            }
            m = grow(s);
            maps.putIfAbsent(key, m);
        }
        return m;
    }

    private Window grow(Site s) {
        int k = radius();
        int t0x = tileOf(s.x());
        int t0z = tileOf(s.z());
        int ox = t0x - k;
        int oz = t0z - k;
        int w = 2 * k + 1;
        int h = w;
        if (!ball.flat()) { // the map box of the reach, with a tile to spare: long round the rim
            double[] box = ball.box((t0x + 0.5) * tile, (t0z + 0.5) * tile, (k + 1.0) * tile);
            ox = tileOf(box[0]);
            oz = tileOf(box[1]);
            w = tileOf(box[2]) - ox + 1;
            h = tileOf(box[3]) - oz + 1;
        }
        boolean[] in = inReach(ox, oz, w, h, t0x, t0z, k);
        int[] probes = new int[w * h];
        float[] going = new float[w * h];
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                if (in[i * h + j]) {
                    probes[i * h + j] = probe(ox + i, oz + j);
                    going[i * h + j] = (float) going(ox + i, oz + j, probes[i * h + j]);
                }
            }
        }
        float[] cost = new float[w * h];
        Arrays.fill(cost, Float.POSITIVE_INFINITY);
        Heap open = new Heap((w + h) * 2);
        int start = (t0x - ox) * h + (t0z - oz);
        cost[start] = 0f;
        open.push(0f, start);
        while (open.size > 0) {
            long e = open.pop();
            float c0 = Float.intBitsToFloat((int) (e >>> 32));
            int at = (int) e;
            if (c0 > cost[at]) {
                continue;
            }
            int i = at / h;
            int j = at % h;
            int here = probes[at];
            for (int di = -1; di <= 1; di++) {
                for (int dj = -1; dj <= 1; dj++) {
                    int ni = i + di;
                    int nj = j + dj;
                    if ((di | dj) == 0 || ni < 0 || nj < 0 || ni >= w || nj >= h || !in[ni * h + nj]) {
                        continue;
                    }
                    int there = probes[ni * h + nj];
                    if (di != 0 && dj != 0 && !wet(here) && !wet(there)
                            && wet(probes[(i + di) * h + j]) && wet(probes[i * h + j + dj])) {
                        continue; // no slipping dry-shod between two water tiles that touch at a corner
                    }
                    double len = len(ox + i, oz + j, di, dj);
                    double walk = len * (going[at] + going[ni * h + nj]) / 2;
                    float c = (float) (c0 + walk + step(here, there, len));
                    if (c < cost[ni * h + nj]) {
                        cost[ni * h + nj] = c;
                        open.push(c, ni * h + nj);
                    }
                }
            }
        }
        return new Window(ox, oz, w, h, cost);
    }

    /**
     * Which tiles of the window lie within the site tile's reach of k whole tiles: a disc on a flat map, a circle of
     * the ball (and short of the south pole) on a sphere's.
     */
    private boolean[] inReach(int ox, int oz, int w, int h, int t0x, int t0z, int k) {
        boolean[] in = new boolean[w * h];
        double[] home = ball.point((t0x + 0.5) * tile, (t0z + 0.5) * tile);
        double limit = ball.chord2For((double) k * tile);
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                double x = (ox + i + 0.5) * tile;
                double z = (oz + j + 0.5) * tile;
                in[i * h + j] = ball.on(x, z) && GlobeMap.chord2(home, ball.point(x, z)) <= limit;
            }
        }
        return in;
    }

    /** The true length, in tiles, of the step (di, dj) out of tile (tx, tz), measured at its middle. */
    private double len(int tx, int tz, int di, int dj) {
        if (ball.flat()) {
            return di != 0 && dj != 0 ? DIAGONAL : 1;
        }
        return Math.max(MIN_STEP, ball.step((tx + 0.5 + di / 2.0) * tile, (tz + 0.5 + dj / 2.0) * tile, di, dj));
    }

    /**
     * A binary min-heap of (cost, index) packed in longs: a non-negative float's bits order as the float does, so
     * comparing the packed longs compares costs first, then indices, with no boxing.
     */
    private static final class Heap {
        private long[] a;
        private int size;

        Heap(int capacity) {
            a = new long[Math.max(16, capacity)];
        }

        void push(float cost, int index) {
            if (size == a.length) {
                a = Arrays.copyOf(a, size * 2);
            }
            long v = (long) Float.floatToIntBits(cost) << 32 | (index & 0xFFFFFFFFL);
            int i = size++;
            while (i > 0 && a[(i - 1) / 2] > v) {
                a[i] = a[(i - 1) / 2];
                i = (i - 1) / 2;
            }
            a[i] = v;
        }

        long pop() {
            long top = a[0];
            long v = a[--size];
            int i = 0;
            while (2 * i + 1 < size) {
                int c = 2 * i + 1;
                if (c + 1 < size && a[c + 1] < a[c]) {
                    c++;
                }
                if (a[c] >= v) {
                    break;
                }
                a[i] = a[c];
                i = c;
            }
            a[i] = v;
            return top;
        }
    }

    /** How hard a tile is to cross, per tile walked: its ground's weight times the seeded roughness. */
    private double going(int tx, int tz, int probe) {
        double ground = switch (Ground.values()[(probe >> 2) & 15]) {
            case OPEN, SHORE, OCEAN, RIVER -> 1.0;
            case DRY -> 1.2;
            case WOOD -> 1.5;
            case SNOW -> 1.6;
            case MARSH -> 2.0;
            case PEAK -> 2.5;
        };
        double rough = ball.flat() ? Seeded.noise(seed, tx / ROUGH_SCALE, tz / ROUGH_SCALE, 115)
                : ball.field(seed, (tx + 0.5) * tile, (tz + 0.5) * tile, ROUGH_SCALE * tile, 115);
        return ground * (MIN_GOING + 1.0 * rough);
    }

    /**
     * A step's toll beyond walking: WATER onto water (the open sea is free to cross once on it), twice that to come
     * ashore from the sea (so a sea's claim keeps to the sea where any land site can reach), and steepness.
     */
    private double step(int from, int to, double len) {
        double c = 0;
        boolean fromSea = (from & SEA) != 0;
        if (fromSea && !wet(to)) {
            c += 2 * WATER;
        } else if (wet(to) && !(fromSea && (to & SEA) != 0)) {
            c += WATER;
        }
        if (!wet(from) && !wet(to)) {
            double slope = Math.abs((from >> 8) - (to >> 8)) / (len * tile);
            c += Math.max(0, slope - FLAT) * STEEP * len;
        }
        return c;
    }

    /**
     * Whether water or a steep rise parts two points: walking the straight line between them tile by tile, the
     * going turns wet or dry (a river, a shore) or a dry step climbs steeper than FLAT, the tolls step() charges.
     */
    boolean parted(double ax, double az, double bx, double bz) {
        int n = Math.max(1, (int) Math.ceil(2 * Math.hypot(bx - ax, bz - az) / tile));
        int px = tileOf(ax);
        int pz = tileOf(az);
        int prev = probe(px, pz);
        for (int s = 1; s <= n; s++) {
            int tx = tileOf(ax + (bx - ax) * s / n);
            int tz = tileOf(az + (bz - az) * s / n);
            if (tx == px && tz == pz) {
                continue;
            }
            int here = probe(tx, tz);
            if (wet(prev) != wet(here)) {
                return true;
            }
            double run = Math.max(MIN_STEP, ball.step((px + tx + 1) * tile / 2.0, (pz + tz + 1) * tile / 2.0, tx - px, tz - pz));
            if (!wet(prev) && Math.abs((prev >> 8) - (here >> 8)) / (run * tile) > FLAT) {
                return true;
            }
            px = tx;
            pz = tz;
            prev = here;
        }
        return false;
    }

    /**
     * A packed coordinate pair as a map key whose hash spreads: a plain pack hashes to x ^ z, which piles every
     * diagonal of a grid into one bucket. Multiplying by an odd constant is one-to-one, so keys stay distinct.
     */
    static long spread(int x, int z) {
        return Seeded.pack(x, z) * 0x9E3779B97F4A7C15L;
    }

    private static boolean wet(int probe) {
        return (probe & WET) != 0;
    }

    /**
     * A tile's probe, packed: height << 8, the centre's ground ordinal << 2, SEA if the centre is ocean, WET if water
     * crosses either midline.
     */
    int probe(int tx, int tz) {
        long key = spread(tx, tz);
        Integer p = tiles.get(key);
        if (p != null) {
            return p;
        }
        int x0 = tx * tile;
        int z0 = tz * tile;
        int cx = x0 + tile / 2;
        int cz = z0 + tile / 2;
        Ground centre = terrain.ground(cx, cz);
        int flags = centre == Ground.OCEAN ? SEA | WET : 0;
        for (int n = 0; n < LINE && flags == 0; n++) {
            int along = (2 * n + 1) * tile / (2 * LINE);
            if (terrain.ground(x0 + along, cz).water() || terrain.ground(cx, z0 + along).water()) {
                flags = WET;
            }
        }
        int packed = terrain.height(cx, cz) << 8 | centre.ordinal() << 2 | flags;
        if (tiles.size() > TILE_CACHE) {
            tiles.clear();
        }
        tiles.put(key, packed);
        return packed;
    }
}
