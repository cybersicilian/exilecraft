package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.Terrain.Ground;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.ToDoubleBiFunction;
import org.junit.jupiter.api.Test;

/**
 * Measures what makes regions irregular (#1420): how widely their sizes vary, how far their shapes are from round,
 * and whether their borders keep to rivers, ridges and the shore. Every measure is taken on whole 320-block cells in the "beyond" ring
 * of GeoFixtures.grid() (so ring borders split nothing), over a 12-kilometre window, and compared with the old
 * layout (each cell to the nearest site of a jittered 960-block lattice), rebuilt here as the baseline.
 */
class RegionShapesTest {
    private static final int CELL = 320;
    private static final int LO = 4000;
    private static final int HI = 16000;
    private static final Cells CELLS = GeoFixtures.grid();

    /** A river along z = 10000 + 260 sin(x / 450), 20 blocks wide. */
    private static double riverZ(double x) {
        return 10000 + 260 * Math.sin(x / 450.0);
    }

    /** A ridge along x = 11500 + 400 sin(z / 800), rising 140 blocks over 200 either side (a slope of 0.7). */
    private static double ridgeX(double z) {
        return 11500 + 400 * Math.sin(z / 800.0);
    }

    private static boolean sea(double x, double z) {
        return x < 5200 + 300 * Math.sin(z / 700.0);
    }

    /**
     * Country to grow over: the open sea west of x = 5200, then rolling land at 70-110 with woods and a few marshes,
     * the river running east-west and the ridge running north-south.
     */
    static Terrain country() {
        return GeoFixtures.terrain((x, z) -> {
            if (sea(x, z)) {
                return Ground.OCEAN;
            }
            if (Math.abs(z - riverZ(x)) < 10) {
                return Ground.RIVER;
            }
            if (Math.sin(x / 530.0 + 1) * Math.sin(z / 610.0) > 0.8) {
                return Ground.MARSH;
            }
            return Math.sin(x / 700.0) * Math.cos(z / 900.0) > 0.4 ? Ground.WOOD : Ground.OPEN;
        }, (x, z) -> {
            if (sea(x, z)) {
                return 40;
            }
            double ridge = Math.max(0, 1 - Math.abs(x - ridgeX(z)) / 200.0);
            return (int) (90 + 20 * Math.sin(x / 600.0) * Math.cos(z / 500.0) + 140 * ridge);
        });
    }

    /** Cell (packed cell coordinates) -> region id, for every cell centred in the window. */
    private static Map<Long, String> layout(BiFunction<Integer, Integer, String> keyAt) {
        Map<Long, String> out = new HashMap<>();
        for (int cx = LO / CELL; cx < HI / CELL; cx++) {
            for (int cz = LO / CELL; cz < HI / CELL; cz++) {
                out.put(Seeded.pack(cx, cz), keyAt.apply(cx * CELL + CELL / 2, cz * CELL + CELL / 2));
            }
        }
        return out;
    }

    /** Region id -> its cells, keeping only regions with no cell on the window's edge (so none is cut short). */
    private static Map<String, Set<Long>> whole(Map<Long, String> layout) {
        Map<String, Set<Long>> by = new HashMap<>();
        Set<String> cut = new HashSet<>();
        layout.forEach((c, k) -> {
            by.computeIfAbsent(k, x -> new HashSet<>()).add(c);
            int x = Seeded.unpackX(c);
            int z = Seeded.unpackZ(c);
            if (x == LO / CELL || z == LO / CELL || x == HI / CELL - 1 || z == HI / CELL - 1) {
                cut.add(k);
            }
        });
        cut.forEach(by::remove);
        return by;
    }

    static double cv(Map<String, Set<Long>> regions) {
        double n = regions.size();
        double mean = regions.values().stream().mapToInt(Set::size).sum() / n;
        double var = regions.values().stream().mapToDouble(s -> (s.size() - mean) * (s.size() - mean)).sum() / n;
        return Math.sqrt(var) / mean;
    }

    /** Rectilinear roundness 16A / P^2: 1 for a square, the roundest shape whole square cells can make. */
    private static double roundness(Set<Long> cells) {
        int edges = 0;
        for (long c : cells) {
            int x = Seeded.unpackX(c);
            int z = Seeded.unpackZ(c);
            for (long n : List.of(Seeded.pack(x + 1, z), Seeded.pack(x - 1, z), Seeded.pack(x, z + 1), Seeded.pack(x, z - 1))) {
                if (!cells.contains(n)) {
                    edges++;
                }
            }
        }
        return 16.0 * cells.size() / ((double) edges * edges);
    }

    static double meanRoundness(Map<String, Set<Long>> regions, int minCells) {
        return regions.values().stream().filter(s -> s.size() >= minCells).mapToDouble(RegionShapesTest::roundness)
                .average().orElseThrow();
    }

    /** The share of regions of at least minCells whose roundness is under q. */
    static double shareBelow(Map<String, Set<Long>> regions, int minCells, double q) {
        List<Set<Long>> big = regions.values().stream().filter(s -> s.size() >= minCells).toList();
        return big.stream().filter(s -> roundness(s) < q).count() / (double) big.size();
    }

    /** Signed blocks from the river (north is negative). */
    static double fromRiver(double x, double z) {
        return z - riverZ(x);
    }

    /** Signed blocks from the ridge's crest (west is negative). */
    static double fromRidge(double x, double z) {
        return x - ridgeX(z);
    }

    /**
     * Of the regions with land within 640 blocks of a line (offset: signed blocks from it), the share with cells
     * well clear of it on both sides.
     */
    static double straddling(Map<String, Set<Long>> regions, ToDoubleBiFunction<Double, Double> offset) {
        int near = 0;
        int both = 0;
        for (Set<Long> cells : regions.values()) {
            boolean north = false;
            boolean south = false;
            boolean close = false;
            for (long c : cells) {
                double off = offset.applyAsDouble(Seeded.unpackX(c) * CELL + CELL / 2.0,
                        Seeded.unpackZ(c) * CELL + CELL / 2.0);
                close |= Math.abs(off) < 640;
                north |= off < -CELL / 2.0;
                south |= off > CELL / 2.0;
            }
            if (close) {
                near++;
                both += north && south ? 1 : 0;
            }
        }
        return both / (double) near;
    }

    /** The old layout: each cell to the nearest site of a 960-block lattice jittered within the middle 70%. */
    private static String oldKey(long seed, int x, int z) {
        double[] c = CELLS.centre(CELLS.cellAt(x, z));
        int bx = Math.floorDiv((int) c[0], 960);
        int bz = Math.floorDiv((int) c[1], 960);
        String best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int sx = bx + dx;
                int sz = bz + dz;
                double px = (sx + 0.15 + 0.7 * Seeded.unit(Seeded.hash(seed, sx, sz, 101))) * 960;
                double pz = (sz + 0.15 + 0.7 * Seeded.unit(Seeded.hash(seed, sx, sz, 102))) * 960;
                double d = (px - c[0]) * (px - c[0]) + (pz - c[1]) * (pz - c[1]);
                if (d < bestD) {
                    bestD = d;
                    best = sx + "," + sz;
                }
            }
        }
        return best;
    }

    static Map<String, Set<Long>> current(long seed, Terrain terrain) {
        Regions r = new Regions(seed, CELLS, terrain, 960, 9);
        return whole(layout((x, z) -> r.keyAt(x, z).id()));
    }

    static Map<String, Set<Long>> old(long seed) {
        return whole(layout((x, z) -> oldKey(seed, x, z)));
    }

    private static final long[] SEEDS = {1L, 42L, 777L};

    /*
     * Thresholds, from measuring six seeds (1, 5, 9, 42, 123, 777): the old lattice's area CV is 0.20-0.22, its mean
     * roundness 0.76-0.79 with at most 2% of regions under 0.55, and 29-40% of the regions by the river (23-36% by the
     * ridge) reach across it. The new layout, kept in one piece by RegionClaims, measures CV 0.61-0.80, roundness
     * 0.65-0.72 with 9-17% under 0.55, at most 8% across the river and at most 4% across the ridge. (Before stray
     * pieces were handed on, split regions counted as ragged and roundness read 0.64-0.70.) Folding slivers under
     * three cells (RegionSlivers) took seeds 1, 42, 777 to CV 0.57-0.64, roundness 0.69-0.72 with 9-10% under 0.55,
     * at most 9% across the river and 5% across the ridge. Each bound sits between
     * the two with margin, so a regression to lattice-like regions fails while seed noise does not.
     */

    @Test
    void sizesVaryWidely() {
        for (long seed : SEEDS) {
            Map<String, Set<Long>> now = current(seed, country());
            double cv = cv(now);
            double was = cv(old(seed));
            assertTrue(cv >= 0.5 && cv >= 2.5 * was, "seed " + seed + ": CV " + cv + " vs old " + was);
            int min = now.values().stream().mapToInt(Set::size).min().orElseThrow();
            int max = now.values().stream().mapToInt(Set::size).max().orElseThrow();
            // From a narrow valley of a few cells (a third of a square kilometre) to a plain of twenty cells and more.
            assertTrue(min <= 2 * RegionSlivers.MIN_CELLS && max >= 20, "seed " + seed + ": sizes " + min + ".." + max);
        }
    }

    @Test
    void noLandRegionIsASliver() {
        // Where claims meet along the river and the ridge they leave strips a cell or two across; RegionSlivers folds
        // each into a neighbour, so no barony is smaller than RegionSlivers.MIN_CELLS.
        Terrain t = country();
        for (long seed : SEEDS) {
            current(seed, t).forEach((k, cells) -> {
                long land = cells.stream().filter(c -> t.ground(Seeded.unpackX(c) * CELL + CELL / 2,
                        Seeded.unpackZ(c) * CELL + CELL / 2) != Ground.OCEAN).count();
                assertTrue(land * 2 <= cells.size() || cells.size() >= RegionSlivers.MIN_CELLS,
                        "seed " + seed + ": region " + k + " has " + cells.size() + " cells");
            });
        }
    }

    @Test
    void sizesVaryOnLevelGroundToo() {
        double cv = cv(current(5L, GeoFixtures.terrain((x, z) -> Ground.OPEN, (x, z) -> 70)));
        assertTrue(cv >= 0.45, "CV " + cv); // spacing and reach weights alone, with no terrain to help
    }

    @Test
    void shapesAreNotRound() {
        for (long seed : SEEDS) {
            Map<String, Set<Long>> now = current(seed, country());
            Map<String, Set<Long>> was = old(seed);
            double round = meanRoundness(now, 4);
            double wasRound = meanRoundness(was, 4);
            assertTrue(round <= wasRound - 0.04, "seed " + seed + ": roundness " + round + " vs old " + wasRound);
            double thin = shareBelow(now, 4, 0.55);
            assertTrue(thin >= 0.08, "seed " + seed + ": " + thin + " of regions are long or ragged");
        }
    }

    @Test
    void bordersKeepToTheRiver() {
        for (long seed : SEEDS) {
            double now = straddling(current(seed, country()), RegionShapesTest::fromRiver);
            double was = straddling(old(seed), RegionShapesTest::fromRiver);
            assertTrue(now <= 0.12 && now < was / 2, "seed " + seed + ": straddling " + now + " vs old " + was);
        }
    }

    @Test
    void bordersKeepToTheRidge() {
        for (long seed : SEEDS) {
            double now = straddling(current(seed, country()), RegionShapesTest::fromRidge);
            double was = straddling(old(seed), RegionShapesTest::fromRidge);
            assertTrue(now <= 0.08 && now < was / 2, "seed " + seed + ": straddling " + now + " vs old " + was);
        }
    }

    /** How many 4-connected pieces a region's cells make. */
    static int pieces(Set<Long> cells) {
        Set<Long> left = new HashSet<>(cells);
        int n = 0;
        while (!left.isEmpty()) {
            n++;
            java.util.ArrayDeque<Long> open = new java.util.ArrayDeque<>(List.of(left.iterator().next()));
            left.remove(open.peek());
            while (!open.isEmpty()) {
                long c = open.poll();
                int x = Seeded.unpackX(c);
                int z = Seeded.unpackZ(c);
                for (long nb : List.of(Seeded.pack(x + 1, z), Seeded.pack(x - 1, z), Seeded.pack(x, z + 1), Seeded.pack(x, z - 1))) {
                    if (left.remove(nb)) {
                        open.add(nb);
                    }
                }
            }
        }
        return n;
    }

    @Test
    void everyRegionIsOnePiece() {
        // Weighted claims can cut a site's land in two, and a cell takes the site of its centre tile: RegionClaims
        // hands every stray piece to a neighbour, so no region has an exclave (the old lattice never did).
        Terrain level = GeoFixtures.terrain((x, z) -> Ground.OPEN, (x, z) -> 70);
        for (long seed : new long[] {1L, 5L, 9L, 42L, 123L, 777L}) {
            for (Terrain t : List.of(country(), level)) {
                current(seed, t).forEach((k, cells) ->
                        assertEquals(1, pieces(cells), "seed " + seed + ": region " + k + " is in pieces"));
            }
        }
    }

    @Test
    void anIslandHoldsTogether() {
        // An island 1,300 blocks across, off a mainland (everything west of x = 8,000) across a strait of 1,350:
        // no region holds land on both, so the island is its own country (or a sea's) and never the mainland's.
        BiFunction<Integer, Integer, Boolean> island = (x, z) -> Math.hypot(x - 10000, z - 10000) < 650;
        Terrain t = GeoFixtures.terrain((x, z) -> island.apply(x, z) || x < 8000 ? Ground.OPEN : Ground.OCEAN,
                (x, z) -> island.apply(x, z) || x < 8000 ? 70 : 40);
        for (long seed = 1; seed <= 12; seed++) {
            Regions r = new Regions(seed, CELLS, t, 960, 9);
            Set<Region.Key> onIsland = new HashSet<>();
            Set<Region.Key> onMainland = new HashSet<>();
            for (int x = 5000; x <= 10880; x += CELL) {
                for (int z = 7000; z <= 13000; z += CELL) {
                    double[] c = CELLS.centre(CELLS.cellAt(x, z));
                    if (island.apply((int) c[0], (int) c[1])) {
                        onIsland.add(r.keyAt(x, z));
                    } else if (c[0] < 8000) {
                        onMainland.add(r.keyAt(x, z));
                    }
                }
            }
            onIsland.retainAll(onMainland);
            assertTrue(onIsland.isEmpty(), "seed " + seed + ": shared with the mainland " + onIsland);
        }
    }

    @Test
    void theSeaIsItsOwnCountry() {
        Regions r = new Regions(42L, CELLS, country(), 960, 9);
        Terrain t = country();
        int mixed = 0;
        int total = 0;
        for (Set<Long> cells : whole(layout((x, z) -> r.keyAt(x, z).id())).values()) {
            long sea = cells.stream().filter(c -> t.ground(Seeded.unpackX(c) * CELL + CELL / 2,
                    Seeded.unpackZ(c) * CELL + CELL / 2) == Ground.OCEAN).count();
            total++;
            mixed += sea > 0 && sea < cells.size() && Math.min(sea, cells.size() - sea) > 1 ? 1 : 0;
        }
        // A coast region may take a cell or so of shallows; none should be half sea, half land.
        assertTrue(mixed <= total / 10, mixed + " of " + total + " regions mix sea and land");
    }

    @Test
    void layoutIsPureOfQueryOrder() {
        Regions a = new Regions(9L, CELLS, country(), 960, 9);
        Regions b = new Regions(9L, CELLS, country(), 960, 9);
        Map<Long, String> forward = layout((x, z) -> a.keyAt(x, z).id());
        for (int cx = HI / CELL - 1; cx >= LO / CELL; cx--) {
            for (int cz = HI / CELL - 1; cz >= LO / CELL; cz--) {
                assertEquals(forward.get(Seeded.pack(cx, cz)), b.keyAt(cx * CELL + CELL / 2, cz * CELL + CELL / 2).id());
            }
        }
    }
}
