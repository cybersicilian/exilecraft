package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.RegionKind.Sample;
import com.cybersicilian.exile_wilderness.geo.RegionSites.Site;
import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The regions of a map: each site claims the land it can reach most cheaply over the terrain (RegionGrowth), so
 * claims spread across plains and along valleys and stop at rivers, shores and steep rises. Sites stand at seeded,
 * uneven spacing (RegionSites), so regions run from sliver valleys and single-cell islands to broad plains. A cell
 * joins whichever site claims its centre and splits by ring, so a region is a clump of whole cells (its edge is
 * where the biomes change) and never crosses a ring border; RegionClaims keeps each clump in one piece, handing a
 * stray piece to the neighbour it touches, and RegionSlivers folds any piece under three cells into the neighbour
 * it shares the longest border with on its own side of water. A region's terrain is read from probes over its own
 * cells.
 *
 * <p>On a sphere's map (Cells.sphereRadius; docs/globe.md § Generated on the sphere) the cells are laid on the ball,
 * sites are kept in proportion to ball area, and reach and growth are measured on the ball (Ball), so regions near
 * the rim are as round on the ball, and as many per area of it, as regions round the Foundry.
 */
public final class Regions {
    /**
     * The Boundary Seas (Ian, 2026-12-01): every cell past the land's circle is one region, one name, wherever you
     * cross into it. Its key sits off the site lattice.
     */
    public static final Region.Key BOUNDARY_SEAS = new Region.Key(Integer.MIN_VALUE, Integer.MIN_VALUE, -1);
    static final String BOUNDARY_SEAS_NAME = "Boundary Seas";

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
    /** How far round, in site slots, a region looks for an earlier neighbour's stem; and how many draws it takes at most. */
    private static final int STEM_REACH = 2;
    private static final int STEM_TRIES = 4;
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
    private final Map<Long, Site> owners = new ConcurrentHashMap<>();
    private final Map<Long, Region.Key> claimedKeys = new ConcurrentHashMap<>();
    private final RegionClaims claims;
    /** The register a build claims names in when no world's is given. */
    private final NameBook ownNames = new NameBook();
    private final RegionSlivers slivers;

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
        Ball ball = Ball.of(cells);
        this.sites = new RegionSites(seed, size, ball);
        this.growth = new RegionGrowth(seed, terrain, Math.max(16, size / 10), size * 5 / 2, ball);
        this.claims = new RegionClaims(cells, growth, this::owner);
        this.slivers = new RegionSlivers(cells, claims, growth, this::claimed, this::full);
    }

    /** Whether a cell lies in a home run already of full size, known from its own site's claim alone. */
    private boolean full(long cell) {
        Region.Key k = claimed(cell);
        return claims.inHome(settledSite(k.sx(), k.sz()), cell, k.ring(), RegionSlivers.MIN_CELLS);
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
        return keyOf(cells.cellAt(x, z));
    }

    /** The region a cell ends in, once slivers have folded (cached by cell). */
    private Region.Key keyOf(long cell) {
        long ck = spread(cell);
        Region.Key k = keys.get(ck);
        if (k == null) {
            double[] c = cells.centre(cell);
            k = cells.boundarySea(c[0], c[1]) ? BOUNDARY_SEAS : slivers.resolve(cell);
            if (keys.size() > KEY_CACHE) {
                keys.clear();
            }
            keys.put(ck, k);
        }
        return k;
    }

    /** The key the claimed layout gives a cell (RegionClaims), before slivers fold into their neighbours. */
    private Region.Key claimed(long cell) {
        long ck = spread(cell);
        Region.Key k = claimedKeys.get(ck);
        if (k == null) {
            double[] c = cells.centre(cell);
            if (cells.boundarySea(c[0], c[1])) {
                return BOUNDARY_SEAS; // its own ring (-1), so no land sliver folds into it
            }
            int ring = cells.ringOf(cell);
            Site s = claims.resolve(owner(growth.tileOf(c[0]), growth.tileOf(c[1])), cell, ring);
            k = new Region.Key(s.sx(), s.sz(), ring);
            if (claimedKeys.size() > KEY_CACHE) {
                claimedKeys.clear();
            }
            claimedKeys.put(ck, k);
        }
        return k;
    }

    /** A packed cell as a map key whose hash spreads (see RegionGrowth.spread). */
    private static long spread(long cell) {
        return cell * 0x9E3779B97F4A7C15L;
    }

    /** The site that claims a tile most cheaply; ties go to the lower slot, so the answer never depends on order. */
    private Site owner(int tx, int tz) {
        long key = RegionGrowth.spread(tx, tz);
        Site s = owners.get(key);
        if (s == null) {
            s = cheapest(tx, tz);
            if (owners.size() > KEY_CACHE) {
                owners.clear();
            }
            owners.put(key, s);
        }
        return s;
    }

    private Site cheapest(int tx, int tz) {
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
        // Past every reach (never on a sound layout, though sites thinned toward the south pole could leave a gap):
        // the nearest site by weighted distance, looking ever wider.
        for (double wide = growth.reach() * 2.0; best == null; wide *= 2) {
            best = sites.near(cx, cz, wide, this::settledSite).stream()
                    .min(Comparator.<Site>comparingDouble(s -> growth.bound(s, tx, tz))
                            .thenComparingInt(Site::sx).thenComparingInt(Site::sz))
                    .orElse(null);
            if (best == null && wide > growth.reach() * 64.0) {
                throw new IllegalStateException("no region site near tile " + tx + ", " + tz);
            }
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

    private static final int[] DI4 = {1, -1, 0, 0};
    private static final int[] DJ4 = {0, 0, 1, -1};

    /**
     * The region graph at one region (RegionOutline): its lattice points, flooded from a point of its home run over
     * every cell that ends in it (so slivers folded into it count), and each lattice step from them into a neighbour.
     * Reads the terrain only as keyAt does. Empty for the Boundary Seas (they ring the world) and for a region whose
     * home run was folded into a neighbour.
     */
    public RegionOutline outline(Region.Key key) {
        int pitch = claims.pitch();
        if (key.equals(BOUNDARY_SEAS)) {
            return RegionOutline.empty(key, pitch);
        }
        RegionClaims.Run run = null;
        for (long p : claims.points(settledSite(key.sx(), key.sz()), key.ring())) {
            long cell = cells.cellAt(claims.block(Seeded.unpackX(p)), claims.block(Seeded.unpackZ(p)));
            if (keyOf(cell).equals(key)) {
                run = claims.flood(cell, c -> keyOf(c).equals(key));
                if (!run.points().isEmpty()) {
                    break;
                }
            }
        }
        if (run == null || run.points().isEmpty()) {
            return RegionOutline.empty(key, pitch);
        }
        List<RegionOutline.Point> points = new ArrayList<>();
        Map<Region.Key, List<RegionOutline.Step>> borders = new HashMap<>();
        for (long p : run.points()) {
            int i = Seeded.unpackX(p);
            int j = Seeded.unpackZ(p);
            int x = claims.block(i);
            int z = claims.block(j);
            points.add(new RegionOutline.Point(x, z));
            for (int d = 0; d < DI4.length; d++) {
                int ox = claims.block(i + DI4[d]);
                int oz = claims.block(j + DJ4[d]);
                Region.Key other = keyOf(cells.cellAt(ox, oz));
                if (!other.equals(key)) {
                    borders.computeIfAbsent(other, k -> new ArrayList<>()).add(new RegionOutline.Step(x, z, ox, oz));
                }
            }
        }
        return new RegionOutline(key, pitch, points, borders);
    }

    /** The site of a region's slot in blocks: {x, z}. */
    public double[] site(int sx, int sz) {
        Site s = settledSite(sx, sz);
        return new double[] {s.x(), s.z()};
    }

    /**
     * The region's probes: points of its home cells (RegionClaims) about as far apart as the old kilometre lattice's
     * grid, or closer for a small region until there are grid of them, or all of them. Reads only its own land.
     */
    public List<Sample> samples(Region.Key key, Terrain terrain) {
        if (key.equals(BOUNDARY_SEAS)) {
            List<Sample> out = new ArrayList<>();
            for (int[] p : cells.boundaryProbes()) {
                out.add(new Sample(p[0], p[1], terrain.height(p[0], p[1]), terrain.ground(p[0], p[1])));
            }
            return out;
        }
        Site site = settledSite(key.sx(), key.sz());
        List<Long> points = claims.points(site, key.ring());
        int stride = Math.max(1, (int) Math.round(2.0 * size / (grid - 1) / claims.pitch()));
        List<Long> picked = pick(points, stride);
        while (picked.size() < grid && stride > 1) {
            stride = Math.max(1, stride / 2);
            picked = pick(points, stride);
        }
        List<Sample> out = new ArrayList<>();
        for (long p : picked) {
            int x = claims.block(Seeded.unpackX(p));
            int z = claims.block(Seeded.unpackZ(p));
            out.add(new Sample(x, z, terrain.height(x, z), terrain.ground(x, z)));
        }
        if (out.isEmpty()) { // a region of cells too small to hold a lattice point: its site alone
            int x = (int) site.x();
            int z = (int) site.z();
            out.add(new Sample(x, z, terrain.height(x, z), terrain.ground(x, z)));
        }
        return out;
    }

    private static List<Long> pick(List<Long> points, int stride) {
        return points.stream().filter(p -> Math.floorMod(Seeded.unpackX(p), stride) == 0
                && Math.floorMod(Seeded.unpackZ(p), stride) == 0).toList();
    }

    /** As below, with the default reading of a sea's shape. */
    public Region build(Region.Key key, Terrain terrain, Voices voices) {
        return build(key, terrain, voices, SeaShape.DEFAULT);
    }

    /** As below, the names claimed in this Regions' own register (a test, a tool with no world). */
    public Region build(Region.Key key, Terrain terrain, Voices voices, SeaShape shape) {
        return build(key, terrain, voices, shape, ownNames);
    }

    /**
     * Builds a region: its kind from its terrain (a sea's from its shape too: bay, strait, deeps), its name in its
     * ring's voice, and its highest point if high. Its name and its peak's are claimed in the world's register, so
     * no other place has them: a region whose first name is taken takes its next draw.
     */
    public Region build(Region.Key key, Terrain terrain, Voices voices, SeaShape shape, NameBook names) {
        return build(draft(key, terrain, shape), voices, names);
    }

    /** A summit a region's climb reached: its column and height. */
    public record Summit(int x, int y, int z) {
    }

    /**
     * The terrain's part of a region (#2479): its kind, the middle of its land, and the summit its climb reaches when it
     * is high ground. All that a build reads of the terrain, so it can be worked out on any thread, many at once; it
     * claims no name, so building from it in a fixed order names regions as building them there would.
     */
    public record Draft(Region.Key key, RegionKind kind, int x, int z, Summit summit) {
    }

    /** As {@link #build}, short of the names: the terrain read alone, on any thread. */
    public Draft draft(Region.Key key, Terrain terrain, SeaShape shape) {
        if (key.equals(BOUNDARY_SEAS)) {
            int[][] probes = cells.boundaryProbes();
            int[] at = probes.length == 0 ? new int[] {0, 0} : probes[0];
            return new Draft(key, RegionKind.SEA, at[0], at[1], null);
        }
        List<Sample> samples = samples(key, terrain);
        RegionKind kind = RegionKind.classify(samples, terrain.seaLevel());
        long sx = 0;
        long sz = 0;
        int n = 0;
        Sample top = null;
        for (Sample s : samples) {
            if (s.ground().water() && !kind.water()) {
                continue;
            }
            sx += s.x();
            sz += s.z();
            n++;
            if (!s.ground().water() && (top == null || s.height() > top.height())) {
                top = s;
            }
        }
        // The probe nearest the middle of its land, so the label point always lies in the region (a crescent's
        // centroid falls outside it).
        double mx = n == 0 ? samples.get(0).x() : (double) sx / n;
        double mz = n == 0 ? samples.get(0).z() : (double) sz / n;
        Sample mid = null;
        for (Sample s : samples) {
            boolean counts = n == 0 || !s.ground().water() || kind.water();
            if (counts && (mid == null || Math.hypot(s.x() - mx, s.z() - mz) < Math.hypot(mid.x() - mx, mid.z() - mz))) {
                mid = s;
            }
        }
        int cx = mid.x();
        int cz = mid.z();
        if (kind == RegionKind.SEA) {
            kind = shape.classify(terrain, cx, cz, size);
        }
        Summit summit = null;
        if (top != null && (kind.high() || top.height() >= terrain.seaLevel() + 70)) {
            summit = climb(key, terrain, top);
        }
        return new Draft(key, kind, cx, cz, summit);
    }

    /** Builds a region from its draft: its name and its peak's claimed in the register, as {@link #build} does. */
    public Region build(Draft d, Voices voices, NameBook names) {
        Region.Key key = d.key();
        if (key.equals(BOUNDARY_SEAS)) {
            names.reserve("region:boundary_seas", BOUNDARY_SEAS_NAME);
            Voice voice = voices.forRing(cells.ringName(cells.ringCount()), seed);
            return new Region(key, RegionKind.SEA, voice.id(), "Boundary", BOUNDARY_SEAS_NAME, d.x(), d.z(), null);
        }
        long h = nameHash(key);
        Voice voice = voices.forRing(cells.ringName(key.ring()), h);
        String first = stem(key, voices);
        RegionKind as = d.kind();
        // The kind is in the owner, so a region the terrain now reads differently is named afresh.
        NameBook.Named named = names.claim("region:" + key.id() + ":" + as.id, roll -> {
            String s = roll == 0 ? first : voice.word("stem", Seeded.mix(h, 1000 + roll));
            return new NameBook.Named(s, voices.name(voice, as.id, s, roll == 0 ? Seeded.mix(h, 2) : Seeded.mix(h, 2000 + roll)));
        });
        String stem = named.stem();
        Region.Peak peak = d.summit() == null ? null
                : peak(key, d.summit(), voices, voice, stem, Seeded.mix(h, 3), names);
        return new Region(key, as, voice.id(), stem, named.name(), d.x(), d.z(), peak);
    }

    private long nameHash(Region.Key key) {
        return Seeded.hash(seed, key.sx(), key.sz(), 0x4E61 + key.ring() * 131);
    }

    /**
     * A region's stem: its first draw, unless an earlier region near it (a lower slot within STEM_REACH, in its ring or
     * either next to it) drew the same first, when it takes its next draw; so neighbours don't share a stem (the
     * 2026-12-01 map had "the Sea of Serwen" three times over). Neighbours are judged by their first draw alone, so this
     * stays a pure function of the key; a slot with no region in that ring is checked anyway, which only costs a redraw.
     */
    String stem(Region.Key key, Voices voices) {
        String s = draw(key, voices, 0);
        for (int roll = 1; roll < STEM_TRIES && takenNear(key, s, voices); roll++) {
            s = draw(key, voices, roll);
        }
        return s;
    }

    private String draw(Region.Key key, Voices voices, int roll) {
        long h = nameHash(key);
        Voice voice = voices.forRing(cells.ringName(key.ring()), h);
        return voice.word("stem", Seeded.mix(h, roll == 0 ? 1 : 40 + roll));
    }

    private boolean takenNear(Region.Key key, String stem, Voices voices) {
        for (int dx = -STEM_REACH; dx <= STEM_REACH; dx++) {
            for (int dz = -STEM_REACH; dz <= STEM_REACH; dz++) {
                for (int r = Math.max(0, key.ring() - 1); r <= Math.min(cells.ringCount(), key.ring() + 1); r++) {
                    Region.Key other = new Region.Key(key.sx() + dx, key.sz() + dz, r);
                    if (earlier(other, key) && stem.equals(draw(other, voices, 0))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean earlier(Region.Key a, Region.Key b) {
        if (a.sx() != b.sx()) {
            return a.sx() < b.sx();
        }
        return a.sz() != b.sz() ? a.sz() < b.sz() : a.ring() < b.ring();
    }

    /** Walks uphill from the highest probe in shrinking steps, staying in the region: the top it reaches. */
    private Summit climb(Region.Key key, Terrain terrain, Sample from) {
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
        return new Summit(x, y, z);
    }

    /** Names a region's summit. */
    private Region.Peak peak(Region.Key key, Summit top, Voices voices, Voice voice, String stem, long h, NameBook names) {
        // Half the peaks share their region's stem (Greywether Pike on the Greywether Fells), half have their own.
        String own = Seeded.unit(h) < 0.5 ? stem : voice.word("stem", Seeded.mix(h, 9));
        NameBook.Named named = names.claim("peak:" + key.id(), roll -> {
            String s = roll == 0 ? own : voice.word("stem", Seeded.mix(h, 900 + roll));
            return new NameBook.Named(s, Voice.capitalise(voices.name(voice, "peak", s,
                    roll == 0 ? Seeded.mix(h, 10) : Seeded.mix(h, 1900 + roll))));
        });
        return new Region.Peak(named.name(), top.x(), top.y(), top.z());
    }
}
