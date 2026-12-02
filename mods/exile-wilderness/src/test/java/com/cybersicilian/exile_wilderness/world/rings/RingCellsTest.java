package com.cybersicilian.exile_wilderness.world.rings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.GeoFixtures;
import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

/**
 * The ring layout laid on the sphere (#1615): tools/ring_map.py draws the same cells, the rings keep their radii, every
 * cell is the same area of ball in every ring, and each ring still has room to site its gating biomes' anchors.
 */
class RingCellsTest {
    static final long[] SEEDS = {2027L, 20261201L, 1L};
    /** The shipped rings' outer radii (rings/overworld.json). */
    static final int[] OUTERS = {1200, 3000, 5400, 7800, 10000};

    /**
     * ring_map.py's digest of every cell and ring on a 201 x 201 grid, 103 blocks apart from (-10,300, -10,300) (past
     * the pole, where a column is read over it). Regenerate with
     * {@code python3 tools/ring_map.py src/main/resources/data/exile_wilderness/rings/overworld.json SEED --digest}
     * whenever the cells change on purpose, in both at once.
     */
    static final String[] RING_MAP_PY = {"1F760EA48D668156", "666EE5089EE1B8FB", "5593657B49ADE2BE"};

    @Test
    void matchesRingMapPy() {
        for (int s = 0; s < SEEDS.length; s++) {
            RingCells cells = GeoFixtures.globe(SEEDS[s]);
            long h = 0;
            for (int i = 0; i < 201; i++) {
                for (int j = 0; j < 201; j++) {
                    long c = cells.cellAt(-10300 + 103 * i, -10300 + 103 * j);
                    h = (h ^ c) * 0x100000001B3L + cells.ringOf(c);
                }
            }
            assertEquals(Long.parseUnsignedLong(RING_MAP_PY[s], 16), h, "seed " + SEEDS[s] + ": 0x" + Long.toHexString(h).toUpperCase());
        }
    }

    @Test
    void ringsKeepTheirRadii() {
        // A column well inside a ring's outer radius is never past it, and one well outside never short of it: the
        // per-cell offset (under 144 blocks), the warp (96) and the cell's own reach move a border, never a ring.
        for (long seed : SEEDS) {
            RingCells cells = GeoFixtures.globe(seed);
            Random rnd = new Random(seed);
            for (int t = 0; t < 20_000; t++) {
                double r = 9700 * Math.sqrt(rnd.nextDouble());
                double a = 2 * Math.PI * rnd.nextDouble();
                int ring = cells.ringOf(cells.cellAt((int) (r * Math.cos(a)), (int) (r * Math.sin(a))));
                for (int k = 0; k < OUTERS.length; k++) {
                    if (r < OUTERS[k] - 640) {
                        assertTrue(ring <= k, "seed " + seed + ": " + r + " out is in ring " + ring);
                    }
                    if (r > OUTERS[k] + 640) {
                        assertTrue(ring > k, "seed " + seed + ": " + r + " out is in ring " + ring);
                    }
                }
            }
        }
    }

    @Test
    void everyRingsCellsAreTheSameAreaOfBall() {
        for (long seed : SEEDS) {
            RingCells cells = GeoFixtures.globe(seed);
            double r = cells.sphereRadius();
            double[][] points = GeoFixtures.even(100_000, r);
            int rings = cells.ringCount();
            double[] ball = new double[rings];
            double[] map = new double[rings];
            for (double[] p : points) {
                double[] m = GlobeMap.fromSphere(p[0], p[1], p[2], r);
                int k = cells.ringOf(cells.cellAt((int) Math.floor(m[0]), (int) Math.floor(m[1])));
                if (k < rings) {
                    ball[k] += 4 * Math.PI * r * r / points.length;
                }
            }
            double inner = 0;
            for (int k = 0; k < rings; k++) { // map area of each ring, nominally, to the pole
                double outer = Math.min(OUTERS[k], Math.PI * r);
                map[k] = Math.PI * (outer * outer - inner * inner);
                inner = outer;
            }
            double total = 0;
            int all = 0;
            for (int k = 0; k < rings; k++) {
                total += ball[k];
                all += cells.cellsInRing(k).size();
            }
            for (int k = 0; k < rings; k++) {
                int n = cells.cellsInRing(k).size();
                double perCell = ball[k] / n;
                assertTrue(Math.abs(perCell / (total / all) - 1) < 0.12,
                        "seed " + seed + ", " + cells.ringName(k) + ": " + n + " cells of " + perCell + " blocks² of ball");
            }
            // On the map an Outlands cell covers several times a Wake cell's ground.
            double wake = map[0] / cells.cellsInRing(0).size();
            double outlands = map[rings - 1] / cells.cellsInRing(rings - 1).size();
            assertTrue(outlands > 4 * wake, "seed " + seed + ": map per cell " + outlands + " vs " + wake);
        }
    }

    /**
     * RingAudit's geometry (#1615): on the sphere the outer rings hold fewer cells, so each ring must still site every
     * gating biome's anchors at their spacing, as RingLayout.placeAnchors does (RingCells.spread). Each biome here
     * suits a third of its ring's cells, in patches where a smooth field of the ball runs highest (climate comes in
     * patches); the real suitability is the climate map's, which needs a boot (RingAudit).
     */
    @Test
    void everyRingHasRoomForItsGatingAnchors() {
        JsonObject data = GeoFixtures.read(GeoFixtures.RINGS);
        int perBiome = data.get("anchors_per_biome").getAsInt();
        List<Integer> gating = new ArrayList<>();
        for (JsonElement e : data.getAsJsonArray("rings")) {
            gating.add(e.getAsJsonObject().getAsJsonArray("guaranteed").size());
        }
        for (long seed : SEEDS) {
            RingCells cells = GeoFixtures.globe(seed);
            for (int k = 0; k < gating.size(); k++) {
                List<Long> ring = cells.cellsInRing(k);
                Set<Long> taken = new HashSet<>();
                double apart = cells.anchorSpacing(k, perBiome);
                for (int g = 0; g < gating.get(k); g++) {
                    int salt = 700 + 31 * k + g;
                    ToDoubleFunction<Long> field = c -> {
                        double[] p = cells.sphere.point(c);
                        return Seeded.noise3(seed, p[0] / 1200, p[1] / 1200, p[2] / 1200, salt);
                    };
                    double[] sorted = ring.stream().mapToDouble(field).sorted().toArray();
                    double third = sorted[sorted.length * 2 / 3];
                    List<Long> free = ring.stream().filter(c -> !taken.contains(c)).toList();
                    List<Long> chosen = cells.spread(free,
                            c -> (field.applyAsDouble(c) >= third ? 1 : 0) + 0.05 * cells.unit(c, salt), perBiome, apart,
                            RingLayout.SUITS);
                    assertEquals(perBiome, chosen.size(), "seed " + seed + ", " + cells.ringName(k) + " (" + ring.size()
                            + " cells, anchors " + apart + " apart): biome " + g + " sited " + chosen.size());
                    taken.addAll(chosen);
                }
            }
        }
    }

    /**
     * Ecoregions (slot sharing, docs/biome-expansion.md) are clumps of whole cells: every cell picks alike
     * within one, a typical one holds several cells, and neighbouring ones pick differently often enough to vary.
     */
    @Test
    void ecoregionsClumpWholeCells() {
        for (long seed : SEEDS) {
            RingCells cells = new RingCells(seed, 320, 96, 3189, List.of("a", "b", "c", "d", "e"), OUTERS, 640);
            java.util.Map<Long, List<Long>> members = new java.util.HashMap<>();
            for (int k = 0; k <= OUTERS.length; k++) {
                for (long c : cells.cellsInRing(k)) {
                    members.computeIfAbsent(cells.ecoregionOf(c), e -> new ArrayList<>()).add(c);
                }
            }
            int multi = 0;
            Set<Integer> picks = new HashSet<>();
            for (List<Long> m : members.values()) {
                int pick = cells.ecoPick(m.get(0), 6, 29);
                picks.add(pick);
                for (long c : m) {
                    assertEquals(pick, cells.ecoPick(c, 6, 29), "seed " + seed + ": one ecoregion, one pick");
                }
                multi += m.size() > 1 ? 1 : 0;
            }
            int total = members.values().stream().mapToInt(List::size).sum();
            assertTrue(total > 2.5 * members.size(), "seed " + seed + ": " + total + " cells in " + members.size() + " ecoregions");
            assertTrue(multi > members.size() / 2, "seed " + seed + ": most ecoregions hold several cells");
            assertEquals(6, picks.size(), "seed " + seed + ": every option is picked somewhere");
        }
    }
}
