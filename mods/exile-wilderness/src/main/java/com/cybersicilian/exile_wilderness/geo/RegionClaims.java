package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.RegionSites.Site;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongPredicate;

/**
 * Keeps every region in one piece. A site's tile claim is the run of tiles it owns that joins its own tile (grown
 * outward from it, so the work stays on its own land and its neighbours' edges); its cells, per ring, are those whose
 * centre tile lies in that claim, and its region is the 4-connected run of them holding its cheapest cell (the home
 * run). Any other cell a site would own (a stray piece cut off by a neighbour's claim or a ring border) is an
 * orphan: its whole run goes to the cheapest neighbouring site whose home run it touches, so it joins that region
 * whole. Connectivity is read on a lattice of points half a tile apart, so it works for any cell shape. Everything is
 * a pure function of the tile owners and the cell layout, so the answer never depends on who asks first.
 *
 * <p>On a sphere's map the lattice stays on the map: connectivity is the same on the ball, and the costs and reach
 * that decide who owns what come from RegionGrowth, measured on the ball.
 */
final class RegionClaims {
    /** The site that owns a tile (Regions.owner). */
    interface Owner {
        Site at(int tx, int tz);
    }

    /** A site's tile claim, and per ring its home cell and home run. */
    private record Claim(Set<Long> tiles, Map<Integer, Long> roots, Map<Integer, Set<Long>> home) {
    }

    /**
     * A flood over the lattice: the cells it took, the lattice points in them, the cells round its edge, and per
     * border (a cell inside against one outside) how many lattice steps cross it: the length of that stretch.
     */
    record Run(Set<Long> cells, List<Long> points, Set<Long> edge, Map<Border, Integer> borders) {
    }

    /** A stretch of a run's border: the cell inside it against the cell outside. */
    record Border(long in, long out) {
    }

    private static final int CLAIM_CACHE = 1_024;
    /**
     * Most lattice points one flood visits; far past any region. Forty cells is under 2,000 points round the Foundry,
     * but on a sphere's map a cell near the rim is 1 / areaScale longer round it (a cell at the land's circle, 9,763
     * out, spans about 1,200 points), so the cap allows for a large region there.
     */
    private static final int FLOOD_CAP = 160_000;

    private final Cells cells;
    private final RegionGrowth growth;
    private final Owner owner;
    private final int pitch;
    private final Map<Long, Claim> claims = new ConcurrentHashMap<>();

    RegionClaims(Cells cells, RegionGrowth growth, Owner owner) {
        this.cells = cells;
        this.growth = growth;
        this.owner = owner;
        this.pitch = Math.max(8, growth.tile() / 2);
    }

    /** Blocks between lattice points. */
    int pitch() {
        return pitch;
    }

    /** The site whose region a cell joins, given the site that owns its centre tile and its ring. */
    Site resolve(Site s, long cell, int ring) {
        if (claim(s).home().getOrDefault(ring, Set.of()).contains(cell)) {
            return s;
        }
        Set<Long> home = claim(s).home().getOrDefault(ring, Set.of());
        Run orphan = flood(cell, c -> cells.ringOf(c) == ring && same(ownerOf(c), s) && !home.contains(c));
        List<Site> takers = new ArrayList<>();
        for (long b : orphan.edge()) {
            Site r = ownerOf(b);
            if (!same(r, s) && cells.ringOf(b) == ring && claim(r).home().getOrDefault(ring, Set.of()).contains(b)
                    && takers.stream().noneMatch(t -> same(t, r))) {
                takers.add(r);
            }
        }
        // A run no neighbour's home touches (hemmed in by other strays) stays where it fell.
        return takers.stream().min(Comparator.<Site>comparingDouble(r -> cheapest(r, orphan.cells()))
                .thenComparingInt(Site::sx).thenComparingInt(Site::sz)).orElse(s);
    }

    /**
     * Whether a cell lies in a site's home run of at least most cells: such a cell is the site's for certain, in a
     * region at least that large, read from the site's own claim with no neighbour's.
     */
    boolean inHome(Site s, long cell, int ring, int most) {
        Set<Long> home = claim(s).home().getOrDefault(ring, Set.of());
        return home.size() >= most && home.contains(cell);
    }

    /** The lattice points of a site's home run in a ring, packed (Seeded.pack of lattice indices); empty if none. */
    List<Long> points(Site s, int ring) {
        Claim c = claim(s);
        Long root = c.roots().get(ring);
        if (root == null) {
            return List.of();
        }
        Set<Long> home = c.home().get(ring);
        return flood(root, home::contains).points();
    }

    /** The block coordinate of a lattice index. */
    int block(int index) {
        return index * pitch + pitch / 2;
    }

    private double cheapest(Site r, Set<Long> run) {
        double best = Double.POSITIVE_INFINITY;
        for (long c : run) {
            best = Math.min(best, costAt(r, c));
        }
        return best;
    }

    private double costAt(Site s, long cell) {
        double[] c = cells.centre(cell);
        return growth.cost(s, growth.tileOf(c[0]), growth.tileOf(c[1]));
    }

    private Site ownerOf(long cell) {
        double[] c = cells.centre(cell);
        return owner.at(growth.tileOf(c[0]), growth.tileOf(c[1]));
    }

    private long centreTile(long cell) {
        double[] c = cells.centre(cell);
        return Seeded.pack(growth.tileOf(c[0]), growth.tileOf(c[1]));
    }

    private static boolean same(Site a, Site b) {
        return a.sx() == b.sx() && a.sz() == b.sz();
    }

    private Claim claim(Site s) {
        long key = RegionGrowth.spread(s.sx(), s.sz());
        Claim c = claims.get(key);
        if (c == null) {
            if (claims.size() > CLAIM_CACHE) {
                claims.clear();
            }
            c = grow(s);
            claims.putIfAbsent(key, c);
        }
        return c;
    }

    /** The site's tile claim (its owned tiles joined to its own), its cells by ring, and each ring's home run. */
    private Claim grow(Site s) {
        Set<Long> tiles = new HashSet<>();
        int t0x = growth.tileOf(s.x());
        int t0z = growth.tileOf(s.z());
        ArrayDeque<Long> open = new ArrayDeque<>();
        if (same(owner.at(t0x, t0z), s)) {
            tiles.add(Seeded.pack(t0x, t0z));
            open.add(Seeded.pack(t0x, t0z));
        }
        while (!open.isEmpty()) {
            long t = open.poll();
            for (int d = 0; d < 8; d++) {
                int nx = Seeded.unpackX(t) + DX8[d];
                int nz = Seeded.unpackZ(t) + DZ8[d];
                long n = Seeded.pack(nx, nz);
                if (!tiles.contains(n) && growth.cost(s, nx, nz) < Double.POSITIVE_INFINITY && same(owner.at(nx, nz), s)) {
                    tiles.add(n);
                    open.add(n);
                }
            }
        }
        // Every cell centred in the claim, found from the lattice points in its tiles; the cheapest in each ring roots it.
        Map<Integer, Long> roots = new HashMap<>();
        Map<Integer, Double> rootCost = new HashMap<>();
        Set<Long> seen = new HashSet<>();
        for (long t : tiles) {
            int tx = Seeded.unpackX(t);
            int tz = Seeded.unpackZ(t);
            for (int i = Math.floorDiv(tx * growth.tile(), pitch); i <= Math.floorDiv((tx + 1) * growth.tile() - 1, pitch); i++) {
                for (int j = Math.floorDiv(tz * growth.tile(), pitch); j <= Math.floorDiv((tz + 1) * growth.tile() - 1, pitch); j++) {
                    long cell = cells.cellAt(block(i), block(j));
                    if (seen.add(cell) && tiles.contains(centreTile(cell))) {
                        int ring = cells.ringOf(cell);
                        double cost = costAt(s, cell);
                        Long was = roots.get(ring);
                        if (was == null || cost < rootCost.get(ring) || (cost == rootCost.get(ring) && cell < was)) {
                            roots.put(ring, cell);
                            rootCost.put(ring, cost);
                        }
                    }
                }
            }
        }
        Map<Integer, Set<Long>> home = new HashMap<>();
        roots.forEach((ring, root) -> home.put(ring,
                Set.copyOf(flood(root, c -> cells.ringOf(c) == ring && tiles.contains(centreTile(c))).cells())));
        return new Claim(Set.copyOf(tiles), Map.copyOf(roots), Map.copyOf(home));
    }

    private static final int[] DX8 = {1, -1, 0, 0, 1, 1, -1, -1};
    private static final int[] DZ8 = {0, 0, 1, -1, 1, -1, 1, -1};

    /**
     * The 4-connected run of lattice points whose cells pass the test, from the points of the start cell (which must
     * pass). A cell too small to hold a lattice point is a run of itself.
     */
    Run flood(long start, LongPredicate in) {
        return flood(start, in, Integer.MAX_VALUE);
    }

    /** As above, stopping once it has taken most cells (its edge and borders are then partial). */
    Run flood(long start, LongPredicate in, int most) {
        Map<Long, Boolean> verdict = new HashMap<>();
        Set<Long> taken = new LinkedHashSet<>();
        Set<Long> edge = new LinkedHashSet<>();
        Map<Border, Integer> borders = new LinkedHashMap<>();
        taken.add(start);
        verdict.put(start, true);
        double[] c = cells.centre(start);
        int ci = Math.floorDiv((int) Math.floor(c[0]), pitch);
        int cj = Math.floorDiv((int) Math.floor(c[1]), pitch);
        Set<Long> visited = new HashSet<>();
        ArrayDeque<Long> open = new ArrayDeque<>();
        for (int di = -2; di <= 2 && open.isEmpty(); di++) { // a point of the start cell near its centre
            for (int dj = -2; dj <= 2 && open.isEmpty(); dj++) {
                if (cells.cellAt(block(ci + di), block(cj + dj)) == start) {
                    open.add(Seeded.pack(ci + di, cj + dj));
                }
            }
        }
        visited.addAll(open);
        List<Long> points = new ArrayList<>();
        while (!open.isEmpty() && points.size() < FLOOD_CAP && taken.size() < most) {
            long p = open.poll();
            points.add(p);
            long here = cells.cellAt(block(Seeded.unpackX(p)), block(Seeded.unpackZ(p)));
            for (int d = 0; d < 4; d++) {
                int ni = Seeded.unpackX(p) + DX8[d];
                int nj = Seeded.unpackZ(p) + DZ8[d];
                long n = Seeded.pack(ni, nj);
                long cell = cells.cellAt(block(ni), block(nj));
                if (!verdict.computeIfAbsent(cell, in::test)) {
                    edge.add(cell); // every step out counts toward its border, even onto a point seen before
                    borders.merge(new Border(here, cell), 1, Integer::sum);
                } else if (visited.add(n)) {
                    taken.add(cell);
                    open.add(n);
                }
            }
        }
        return new Run(taken, points, edge, borders);
    }
}
