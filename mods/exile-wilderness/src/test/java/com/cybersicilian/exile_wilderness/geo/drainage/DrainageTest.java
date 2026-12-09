package com.cybersicilian.exile_wilderness.geo.drainage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.google.gson.JsonParser;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;

class DrainageTest {
    static final int SEA = 63;

    static DrainageGrid grid(int radius, int cell, IntBinaryOperator surface) {
        DrainageGrid g = DrainageGrid.around(radius, cell, SEA, 2);
        for (int j = 0; j < g.size(); j++) {
            for (int i = 0; i < g.size(); i++) {
                int k = g.index(i, j);
                g.surface()[k] = g.sink(k) ? 40 : surface.applyAsInt((int) g.centre(i), (int) g.centre(j));
            }
        }
        return g;
    }

    /** The test terrains' rims are sized for water tunnelling under more than five blocks of ground. */
    static DrainageConfig config(double streamArea, int lakeMaxDepth) {
        DrainageConfig d = DrainageConfig.DEFAULT;
        return new DrainageConfig(true, 16, streamArea, d.dryFloor(), d.lakeDepth(), d.lakeCells(), lakeMaxDepth,
                d.lakeMaxCells(), d.minHalf(), d.widthScale(), streamArea, d.maxHalf(), 5, d.headroom(),
                d.jitter(), d.bow(), d.current(), d.riverArea());
    }

    /** A cone: highest in the middle, falling to the sea at the edge. Its rim gathers about r/2 cells of rain (12 at r 25). */
    static int cone(int x, int z) {
        return SEA + (int) ((400 - Math.hypot(x, z)) / 8);
    }

    /** Every wet cell's way to the sea runs through wet cells, never rising. */
    static void assertDrains(DrainagePlan plan) {
        DrainageGrid g = plan.grid();
        for (int k = 0; k < g.cells(); k++) {
            if (!plan.wet(k)) {
                continue;
            }
            int c = k;
            int steps = 0;
            while (!plan.sea(c)) {
                assertTrue(plan.wet(c), "a wet cell drains through a dry one at " + c);
                int p = plan.parent(c);
                if (!plan.sea(p)) {
                    assertTrue(plan.level(p) <= plan.level(c), "water rises from " + c + " to " + p);
                }
                c = p;
                assertTrue(++steps <= g.cells(), "a route that never reaches the sea");
            }
        }
    }

    @Test
    void everyCellOfAConeDrainsToTheSea() {
        DrainageGrid g = grid(400, 16, DrainageTest::cone);
        DrainagePlan plan = DrainagePlan.solve(g, null, config(6, 12));
        for (int k = 0; k < g.cells(); k++) {
            if (!g.sink(k)) {
                assertTrue(plan.stepsToSea(k) <= g.cells());
                assertEquals(g.top(k), plan.fill(k), "a cone has no basins");
            }
        }
        assertTrue(plan.stats.streamCells() > 0);
        assertEquals(0, plan.stats.lakes());
        assertDrains(plan);
    }

    @Test
    void catchmentGrowsDownstream() {
        DrainageGrid g = grid(400, 16, DrainageTest::cone);
        DrainagePlan plan = DrainagePlan.solve(g, null, config(20, 12));
        for (int k = 0; k < g.cells(); k++) {
            int p = plan.parent(k);
            if (p >= 0 && !g.sink(k) && !g.sink(p)) {
                assertTrue(plan.catchment(p) > plan.catchment(k));
            }
        }
    }

    /** A crater: a rim at r 150, a bowl inside it, the land falling to the sea outside. */
    static int crater(int x, int z) {
        double r = Math.hypot(x, z);
        return r < 150 ? 90 + (int) (r / 15) : SEA + 40 - (int) ((r - 150) / 8);
    }

    @Test
    void aCraterHoldsALakeThatSpillsOverItsRim() {
        DrainageGrid g = grid(400, 16, DrainageTest::crater);
        DrainagePlan plan = DrainagePlan.solve(g, null, config(1e9, 40));
        int middle = g.index(g.cellOf(0), g.cellOf(0));
        int brim = plan.fill(middle);
        assertEquals(brim, plan.lake(middle), "the lake stands at its brim");
        assertTrue(plan.wet(middle));
        assertEquals(1, plan.stats.lakes());
        assertEquals(0, plan.stats.sealedWaters());
        assertDrains(plan);
    }

    @Test
    void aBasinDeeperThanALakeMayStandDrainsUnderground() {
        DrainageGrid g = grid(400, 16, DrainageTest::crater);
        DrainagePlan plan = DrainagePlan.solve(g, null, config(1e9, 4));
        int middle = g.index(g.cellOf(0), g.cellOf(0));
        int floor = g.top(middle);
        assertEquals(floor + 4, plan.lake(middle));
        assertEquals(1, plan.stats.sealedWaters());
        assertTrue(plan.stats.buriedCells() > 0, "the outflow tunnels through the rim");
        assertDrains(plan);
    }

    /**
     * A lake below its brim pours out along one line, not a sheet: one pool cell leaves the pool, and every other wet
     * cell lies on that outlet's way to the sea (#1625). The flood crosses the crater's dry shelf in parallel lines,
     * which each used to carry water.
     */
    @Test
    void aLakeBelowItsBrimPoursOutAlongOneLine() {
        DrainageGrid g = grid(400, 16, DrainageTest::crater);
        DrainagePlan plan = DrainagePlan.solve(g, null, config(1e9, 4));
        java.util.function.IntPredicate pool = k -> plan.lake(k) != DrainagePlan.DRY && g.top(k) < plan.lake(k);
        int outlet = -1;
        int exits = 0;
        for (int k = 0; k < g.cells(); k++) {
            if (pool.test(k) && !pool.test(plan.parent(k))) {
                exits++;
                outlet = k;
            }
        }
        assertEquals(1, exits, "cells leaving the pool");
        java.util.Set<Integer> way = new java.util.HashSet<>();
        for (int c = outlet; !plan.sea(c); c = plan.parent(c)) {
            way.add(c);
        }
        for (int k = 0; k < g.cells(); k++) {
            if (plan.wet(k) && !pool.test(k) && !plan.sea(k)) {
                assertTrue(way.contains(k), "wet cell " + k + " off the outlet's way");
            }
        }
        assertTrue(plan.stats.buriedCells() > 0, "the outflow still tunnels through the rim");
        assertDrains(plan);
    }

    @Test
    void seaWaterShutInByLandKeepsSeaLevelAndDrainsUnderIt() {
        // A pool below sea level in the middle of a high plateau.
        DrainageGrid g = grid(400, 16, (x, z) -> Math.hypot(x, z) < 60 ? 50 : SEA + 30 - (int) (Math.hypot(x, z) / 20));
        DrainagePlan plan = DrainagePlan.solve(g, null, config(1e9, 12));
        int middle = g.index(g.cellOf(0), g.cellOf(0));
        assertTrue(g.water(middle));
        assertFalse(plan.sea(middle), "shut in: not level with the sea by any open way");
        assertEquals(SEA - 1, plan.lake(middle));
        assertTrue(plan.wet(middle));
        for (int c = middle; !plan.sea(c); c = plan.parent(c)) {
            assertEquals(SEA - 1, plan.level(c), "its way out runs at sea level");
        }
        assertDrains(plan);
    }

    @Test
    void roughLandDrainsEverywhere() {
        DrainageGrid g = grid(600, 16, (x, z) -> SEA + (int) (60 * Seeded.noise(7, x / 90.0, z / 90.0, 1)
                + 25 * Seeded.noise(7, x / 30.0, z / 30.0, 2) - Math.hypot(x, z) / 12));
        float[] rain = new float[g.cells()];
        for (int k = 0; k < rain.length; k++) {
            rain[k] = (float) Seeded.noise(9, g.col(k) / 7.0, g.row(k) / 7.0, 3);
        }
        DrainagePlan plan = DrainagePlan.solve(g, rain, config(12, 8));
        assertTrue(plan.stats.lakes() > 0, "rough noise leaves basins");
        assertTrue(plan.stats.streamCells() > 0);
        assertDrains(plan);
    }

    @Test
    void neighbouringChunksPaintTheSameColumns() {
        DrainageGrid g = grid(400, 16, DrainageTest::crater);
        Channel ch = new Channel(DrainagePlan.solve(g, null, config(4, 40)), 42);
        Channel.Columns whole = ch.paint(-24, 136, 48, 48);
        assertTrue(whole.any());
        for (int bz = 0; bz < 3; bz++) {
            for (int bx = 0; bx < 3; bx++) {
                Channel.Columns part = ch.paint(-24 + bx * 16, 136 + bz * 16, 16, 16);
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int wx = part.x0 + x;
                        int wz = part.z0 + z;
                        int a = whole.index(wx, wz);
                        int b = part.index(wx, wz);
                        assertEquals(whole.level[a], part.level[b]);
                        assertEquals(whole.depth[a], part.depth[b]);
                        assertEquals(whole.lake[a], part.lake[b]);
                        assertEquals(whole.flow[a], part.flow[b]);
                        assertEquals(whole.owner[a], part.owner[b]);
                    }
                }
            }
        }
    }

    /** A lake's shore wanders off its cells' squares (Ian, 2026-12-04: "your bodies of water have straight edges"). */
    @Test
    void lakeShoresAreNotTheGridsSquares() {
        DrainageGrid g = grid(400, 16, DrainageTest::crater);
        Channel ch = new Channel(DrainagePlan.solve(g, null, config(4, 40)), 42);
        DrainagePlan plan = ch.plan();
        int span = g.size() * g.cell();
        Channel.Columns cols = ch.paint(g.origin(), g.origin(), span, span);
        int past = 0;
        int short_ = 0;
        int lakes = 0;
        for (int z = cols.z0; z < cols.z0 + cols.h; z++) {
            for (int x = cols.x0; x < cols.x0 + cols.w; x++) {
                boolean painted = cols.lake[cols.index(x, z)] != DrainagePlan.DRY;
                boolean cell = plan.lake(ch.cellAt(x, z)) != DrainagePlan.DRY;
                lakes += cell ? 1 : 0;
                past += painted && !cell ? 1 : 0;
                short_ += cell && !painted ? 1 : 0;
            }
        }
        assertTrue(lakes > 0, "the crater holds a lake");
        assertTrue(past > 0, "the shore never reaches past the lake's cells");
        assertTrue(short_ > 0, "the shore never rounds a corner of the lake's cells");
        assertTrue(past + short_ < lakes, "the shore strays further than the lake is big");
    }

    @Test
    void aStreamIsPaintedAlongItsCourse() {
        DrainageGrid g = grid(400, 16, DrainageTest::cone);
        Channel ch = new Channel(DrainagePlan.solve(g, null, config(6, 12)), 3);
        DrainagePlan plan = ch.plan();
        int painted = 0;
        for (int k = 0; k < g.cells(); k++) {
            if (plan.wet(k) && !plan.sea(plan.parent(k))) {
                double[] n = ch.node(k);
                Channel.Columns c = ch.paint((int) Math.floor(n[0]) - 6, (int) Math.floor(n[1]) - 6, 13, 13);
                // At its node the water stands as high as the ground there, between the plan's level for the cell
                // and the highest it could have come in at.
                boolean near = false;
                for (int v : c.level) {
                    near |= v != DrainagePlan.DRY && v >= plan.level(plan.parent(k)) && v <= plan.level(k) + 6;
                }
                assertTrue(near, "no water painted at the node of wet cell " + k);
                painted++;
            }
        }
        assertTrue(painted > 0);
    }

    @Test
    void configReadsOnlyWhatItNames() {
        DrainageConfig c = DrainageConfig.parse(JsonParser.parseString("{\"cell\": 48, \"stream_area\": 30, \"width_area\": 90}").getAsJsonObject());
        assertEquals(48, c.cell());
        assertEquals(30, c.streamArea());
        assertEquals(DrainageConfig.DEFAULT.lakeMaxDepth(), c.lakeMaxDepth());
        assertTrue(c.enabled());
        DrainageConfig d = DrainageConfig.DEFAULT;
        assertArrayEquals(new double[] {d.minHalf() + d.widthScale(), d.maxHalf()}, new double[] {c.halfWidth(90), c.halfWidth(1e9)},
                1e-9);
    }

    /** Only a headwater is a creek (Ian, 2 Dec 2026): streams soon pass 4 blocks, and rivers are wide. */
    @Test
    void onlyHeadwatersAreNarrow() {
        DrainageConfig d = DrainageConfig.DEFAULT;
        double head = 2 * d.halfWidth(d.streamArea());
        assertTrue(head >= 4 && head < 5, "a headwater is " + head + " wide");
        assertTrue(2 * d.halfWidth(40) >= 6.5, "a stream of 40 cells is " + 2 * d.halfWidth(40) + " wide");
        assertTrue(2 * d.halfWidth(d.riverArea()) >= 14, "a river is " + 2 * d.halfWidth(d.riverArea()) + " wide");
        assertEquals(32, 2 * d.halfWidth(5_000), 1e-9);
    }
}
