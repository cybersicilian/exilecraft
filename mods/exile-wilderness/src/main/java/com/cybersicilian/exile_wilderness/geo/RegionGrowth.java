package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.RegionSites.Site;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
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
    private static final int TILE_CACHE = 400_000;
    private static final int MAP_CACHE = 2_000;

    private static final int WET = 1;
    private static final int SEA = 2;

    private final long seed;
    private final Terrain terrain;
    private final int tile;
    private final int reach;
    private final Map<Long, Integer> tiles = new ConcurrentHashMap<>();
    private final Map<Long, float[]> maps = new ConcurrentHashMap<>();

    /** tile: blocks per grid tile; reach: blocks a site's claim can run before it gives out. */
    RegionGrowth(long seed, Terrain terrain, int tile, int reach) {
        this.seed = seed;
        this.terrain = terrain;
        this.tile = tile;
        this.reach = reach;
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
        int k = radius();
        int ox = tileOf(s.x()) - k;
        int oz = tileOf(s.z()) - k;
        int i = tx - ox;
        int j = tz - oz;
        int side = 2 * k + 1;
        if (i < 0 || j < 0 || i >= side || j >= side) {
            return Double.POSITIVE_INFINITY;
        }
        return map(s)[i * side + j] / s.weight();
    }

    /** A cheap lower bound on cost: no path is shorter than the straight line over the easiest going. */
    double bound(Site s, int tx, int tz) {
        double dx = tx - tileOf(s.x());
        double dz = tz - tileOf(s.z());
        return Math.sqrt(dx * dx + dz * dz) * MIN_GOING / s.weight();
    }

    private int radius() {
        return (int) Math.ceil((double) reach / tile);
    }

    private float[] map(Site s) {
        long key = spread(s.sx(), s.sz());
        float[] m = maps.get(key);
        if (m == null) {
            if (maps.size() > MAP_CACHE) {
                maps.clear();
            }
            m = grow(s);
            maps.putIfAbsent(key, m);
        }
        return m;
    }

    private float[] grow(Site s) {
        int k = radius();
        int side = 2 * k + 1;
        int ox = tileOf(s.x()) - k;
        int oz = tileOf(s.z()) - k;
        int[] probes = new int[side * side];
        float[] going = new float[side * side];
        for (int i = 0; i < side; i++) {
            for (int j = 0; j < side; j++) {
                if (inDisc(i, j, k)) {
                    probes[i * side + j] = probe(ox + i, oz + j);
                    going[i * side + j] = (float) going(ox + i, oz + j, probes[i * side + j]);
                }
            }
        }
        float[] cost = new float[side * side];
        Arrays.fill(cost, Float.POSITIVE_INFINITY);
        Heap open = new Heap(side * 4);
        cost[k * side + k] = 0f;
        open.push(0f, k * side + k);
        while (open.size > 0) {
            long e = open.pop();
            float c0 = Float.intBitsToFloat((int) (e >>> 32));
            int at = (int) e;
            if (c0 > cost[at]) {
                continue;
            }
            int i = at / side;
            int j = at % side;
            int here = probes[at];
            for (int di = -1; di <= 1; di++) {
                for (int dj = -1; dj <= 1; dj++) {
                    int ni = i + di;
                    int nj = j + dj;
                    if ((di | dj) == 0 || !inDisc(ni, nj, k)) {
                        continue;
                    }
                    int there = probes[ni * side + nj];
                    if (di != 0 && dj != 0 && !wet(here) && !wet(there)
                            && wet(probes[(i + di) * side + j]) && wet(probes[i * side + j + dj])) {
                        continue; // no slipping dry-shod between two water tiles that touch at a corner
                    }
                    double len = di != 0 && dj != 0 ? Math.sqrt(2) : 1;
                    double walk = len * (going[at] + going[ni * side + nj]) / 2;
                    float c = (float) (c0 + walk + step(here, there, len));
                    if (c < cost[ni * side + nj]) {
                        cost[ni * side + nj] = c;
                        open.push(c, ni * side + nj);
                    }
                }
            }
        }
        return cost;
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

    /** Whether grid index (i, j) lies in the disc of radius k round (k, k), the reach a map covers. */
    private static boolean inDisc(int i, int j, int k) {
        return (i - k) * (i - k) + (j - k) * (j - k) <= k * k;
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
        return ground * (MIN_GOING + 1.0 * Seeded.noise(seed, tx / ROUGH_SCALE, tz / ROUGH_SCALE, 115));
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
            if (!wet(prev) && Math.abs((prev >> 8) - (here >> 8)) / (Math.hypot(tx - px, tz - pz) * tile) > FLAT) {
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
