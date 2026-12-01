package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.RegionKind.Sample;
import com.cybersicilian.exile_wilderness.geo.RegionSites.Site;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The regions of a map: each site claims the land it can reach most cheaply over the terrain (RegionGrowth), so
 * claims spread across plains and along valleys and stop at rivers, shores and steep rises. Sites stand at seeded,
 * uneven spacing (RegionSites), so regions run from sliver valleys and single-cell islands to broad plains. A cell
 * joins whichever site claims its centre and splits by ring, so a region is a clump of whole cells (its edge is
 * where the biomes change) and never crosses a ring border. A region's terrain is read from a grid of probes.
 */
public final class Regions {
    /** Ground for callers with no terrain: open and level everywhere, so growth is plain weighted distance. */
    private static final Terrain LEVEL = new Terrain() {
        @Override
        public Ground ground(int x, int z) {
            return Ground.OPEN;
        }

        @Override
        public int height(int x, int z) {
            return 64;
        }

        @Override
        public int seaLevel() {
            return 63;
        }
    };
    private static final int KEY_CACHE = 200_000;
    /** Tries at jittering a site onto dry ground before it stays where it fell. */
    private static final int DRY_TRIES = 4;

    private final long seed;
    private final Cells cells;
    private final int size;
    private final int grid;
    private final RegionSites sites;
    private final RegionGrowth growth;
    private final Map<Long, Region.Key> keys = new ConcurrentHashMap<>();
    private final Map<Long, Site> settled = new ConcurrentHashMap<>();

    /** As below, on level open ground: sites still stand unevenly, but claims ignore the terrain. */
    public Regions(long seed, Cells cells, int size, int grid) {
        this(seed, cells, LEVEL, size, grid);
    }

    /**
     * size: the mean spacing of region sites in blocks (about a kilometre; sites stand from half to one and a half
     * of it apart); grid: probes per side over a size-wide patch; terrain: what claims grow over.
     */
    public Regions(long seed, Cells cells, Terrain terrain, int size, int grid) {
        this.seed = seed;
        this.cells = cells;
        this.size = size;
        this.grid = Math.max(3, grid);
        this.sites = new RegionSites(seed, size);
        this.growth = new RegionGrowth(seed, terrain, Math.max(16, size / 10), size * 5 / 2);
    }

    public Cells cells() {
        return cells;
    }

    /** The mean spacing of region sites in blocks. */
    public int size() {
        return size;
    }

    /** The region key at a column if it is already worked out, else null: never reads the terrain. */
    public Region.Key known(int x, int z) {
        return keys.get(spread(cells.cellAt(x, z)));
    }

    /**
     * The region key at a column. The first answer in a stretch of country reads the terrain round every site that
     * could claim it, which takes a while on a real world: off the main thread, use Geography.keyNow.
     */
    public Region.Key keyAt(int x, int z) {
        long cell = cells.cellAt(x, z);
        long ck = spread(cell);
        Region.Key k = keys.get(ck);
        if (k == null) {
            double[] c = cells.centre(cell);
            Site s = owner(growth.tileOf(c[0]), growth.tileOf(c[1]));
            k = new Region.Key(s.sx(), s.sz(), cells.ringOf(cell));
            if (keys.size() > KEY_CACHE) {
                keys.clear();
            }
            keys.put(ck, k);
        }
        return k;
    }

    /** A packed cell as a map key whose hash spreads (see RegionGrowth.spread). */
    private static long spread(long cell) {
        return cell * 0x9E3779B97F4A7C15L;
    }

    /** The site that claims a tile most cheaply; ties go to the lower slot, so the answer never depends on order. */
    private Site owner(int tx, int tz) {
        double cx = (tx + 0.5) * growth.tile();
        double cz = (tz + 0.5) * growth.tile();
        List<Site> near = new ArrayList<>(sites.near(cx, cz, growth.reach() + growth.tile(), this::settledSite));
        near.sort(Comparator.<Site>comparingDouble(s -> growth.bound(s, tx, tz))
                .thenComparingInt(Site::sx).thenComparingInt(Site::sz));
        Site best = null;
        double bestCost = Double.POSITIVE_INFINITY;
        for (Site s : near) {
            if (growth.bound(s, tx, tz) > bestCost) {
                break; // no farther site can do better than the straight line
            }
            double c = growth.cost(s, tx, tz);
            if (c < bestCost || (c == bestCost && best != null && before(s, best))) {
                best = s;
                bestCost = c;
            }
        }
        if (best == null) { // past every reach (never on a sound layout): the nearest site by weighted distance
            List<Site> wide = sites.near(cx, cz, growth.reach() * 2.0, this::settledSite);
            best = wide.stream().min(Comparator.<Site>comparingDouble(s -> growth.bound(s, tx, tz))
                    .thenComparingInt(Site::sx).thenComparingInt(Site::sz)).orElseThrow();
        }
        return best;
    }

    private static boolean before(Site a, Site b) {
        return a.sx() != b.sx() ? a.sx() < b.sx() : a.sz() < b.sz();
    }

    /**
     * The slot's site, stepped onto dry ground when a later jitter lands there: so no region starts astride a river,
     * and land in the slot (a coast, an island) gets the site before the sea does. A slot all water keeps a sea site.
     */
    private Site settledSite(int sx, int sz) {
        long key = RegionGrowth.spread(sx, sz);
        Site s = settled.get(key);
        if (s == null) {
            s = sites.at(sx, sz, 0);
            for (int t = 1; t < DRY_TRIES && growth.water((int) s.x(), (int) s.z()); t++) {
                s = sites.at(sx, sz, t);
            }
            if (growth.water((int) s.x(), (int) s.z())) {
                s = sites.at(sx, sz, 0);
            }
            settled.putIfAbsent(key, s);
        }
        return s;
    }

    /** The site of a region's slot in blocks: {x, z}. */
    public double[] site(int sx, int sz) {
        Site s = settledSite(sx, sz);
        return new double[] {s.x(), s.z()};
    }

    /**
     * The region's probes: a grid as fine as the old kilometre lattice's over everything its site could claim,
     * keeping the points that fall in it; then, for a small region, a finer grid over what the first found.
     */
    public List<Sample> samples(Region.Key key, Terrain terrain) {
        double[] s = site(key.sx(), key.sz());
        double step = 2.0 * size / (grid - 1);
        int reach = growth.reach();
        List<Sample> out = probe(key, terrain, s[0] - reach, s[1] - reach, s[0] + reach, s[1] + reach, step);
        if (out.size() >= grid) {
            return out;
        }
        double x0 = s[0] - reach;
        double z0 = s[1] - reach;
        double x1 = s[0] + reach;
        double z1 = s[1] + reach;
        if (!out.isEmpty()) {
            x0 = out.stream().mapToInt(Sample::x).min().orElseThrow() - step;
            z0 = out.stream().mapToInt(Sample::z).min().orElseThrow() - step;
            x1 = out.stream().mapToInt(Sample::x).max().orElseThrow() + step;
            z1 = out.stream().mapToInt(Sample::z).max().orElseThrow() + step;
        }
        List<Sample> fine = probe(key, terrain, x0, z0, x1, z1, step / 4);
        return fine.isEmpty() ? out : fine;
    }

    private List<Sample> probe(Region.Key key, Terrain terrain, double x0, double z0, double x1, double z1, double step) {
        List<Sample> out = new ArrayList<>();
        for (double fx = x0; fx <= x1; fx += step) {
            for (double fz = z0; fz <= z1; fz += step) {
                int x = (int) Math.round(fx);
                int z = (int) Math.round(fz);
                if (keyAt(x, z).equals(key)) {
                    out.add(new Sample(x, z, terrain.height(x, z), terrain.ground(x, z)));
                }
            }
        }
        return out;
    }

    /** Builds a region: its kind from its terrain, its name in its ring's voice, and its highest point if high. */
    public Region build(Region.Key key, Terrain terrain, Voices voices) {
        List<Sample> samples = samples(key, terrain);
        RegionKind kind = RegionKind.classify(samples, terrain.seaLevel());
        long h = Seeded.hash(seed, key.sx(), key.sz(), 0x4E61 + key.ring() * 131);
        Voice voice = voices.forRing(cells.ringName(key.ring()), h);
        String stem = voice.word("stem", Seeded.mix(h, 1));
        String name = voices.name(voice, kind.id, stem, Seeded.mix(h, 2));
        long sx = 0;
        long sz = 0;
        int n = 0;
        Sample top = null;
        for (Sample s : samples) {
            if (s.ground().water() && kind != RegionKind.SEA) {
                continue;
            }
            sx += s.x();
            sz += s.z();
            n++;
            if (!s.ground().water() && (top == null || s.height() > top.height())) {
                top = s;
            }
        }
        double[] site = site(key.sx(), key.sz());
        int cx = n == 0 ? (int) site[0] : (int) (sx / n);
        int cz = n == 0 ? (int) site[1] : (int) (sz / n);
        Region.Peak peak = null;
        if (top != null && (kind.high() || top.height() >= terrain.seaLevel() + 70)) {
            peak = climb(key, terrain, top, voices, voice, stem, Seeded.mix(h, 3));
        }
        return new Region(key, kind, voice.id(), stem, name, cx, cz, peak);
    }

    /** Walks uphill from the highest probe in shrinking steps, staying in the region, and names the top. */
    private Region.Peak climb(Region.Key key, Terrain terrain, Sample from, Voices voices, Voice voice, String stem, long h) {
        int x = from.x();
        int z = from.z();
        int y = from.height();
        for (int step = size / 16; step >= 4; step /= 2) {
            boolean moved = true;
            for (int guard = 0; moved && guard < 8; guard++) {
                moved = false;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int nx = x + dx * step;
                        int nz = z + dz * step;
                        if ((dx | dz) == 0 || !keyAt(nx, nz).equals(key)) {
                            continue;
                        }
                        int ny = terrain.height(nx, nz);
                        if (ny > y) {
                            x = nx;
                            z = nz;
                            y = ny;
                            moved = true;
                        }
                    }
                }
            }
        }
        // Half the peaks share their region's stem (Greywether Pike on the Greywether Fells), half have their own.
        String own = Seeded.unit(h) < 0.5 ? stem : voice.word("stem", Seeded.mix(h, 9));
        return new Region.Peak(Voice.capitalise(voices.name(voice, "peak", own, Seeded.mix(h, 10))), x, y, z);
    }
}
