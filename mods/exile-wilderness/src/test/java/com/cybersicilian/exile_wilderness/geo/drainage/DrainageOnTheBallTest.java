package com.cybersicilian.exile_wilderness.geo.drainage;

import static com.cybersicilian.exile_wilderness.geo.drainage.DrainageTest.SEA;
import static com.cybersicilian.exile_wilderness.geo.drainage.DrainageTest.config;
import static com.cybersicilian.exile_wilderness.geo.drainage.DrainageTest.grid;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import org.junit.jupiter.api.Test;

/**
 * Drainage counted on the ball (#1616): a cell r out on the overworld's map stands for areaScale(r) cells of ground, so
 * the same landform gathers less rain the nearer it lies to the rim, and its river systems grow smaller.
 */
class DrainageOnTheBallTest {
    /** The overworld's sphere as BoundarySea reads it: the pole rounded to a whole block, over pi. */
    private static final double R = Math.round(Math.PI * 3189) / Math.PI;
    private static final int ISLAND = 600;
    private static final int LATTICE = 1600;

    /** Identical rough islands on a lattice (each centred on a cell edge, so each falls on the cells alike), sea between. */
    private static int islands(int x, int z) {
        int cx = Math.round((float) x / LATTICE) * LATTICE;
        int cz = Math.round((float) z / LATTICE) * LATTICE;
        int lx = x - cx;
        int lz = z - cz;
        double d = Math.hypot(lx, lz);
        if (d >= ISLAND) {
            return 40;
        }
        return SEA + 1 + (int) ((ISLAND - d) / 6 + 14 * Seeded.noise(5, lx / 120.0, lz / 120.0, 1)
                + 6 * Seeded.noise(5, lx / 40.0, lz / 40.0, 2));
    }

    private static boolean onIsland(DrainageGrid g, int k, int cx, int cz) {
        return Math.hypot(g.centre(g.col(k)) - cx, g.centre(g.row(k)) - cz) < ISLAND;
    }

    @Test
    void aFlatGridGathersOneCellOfRainPerCell() {
        DrainageGrid g = grid(400, 16, (x, z) -> SEA + (int) ((400 - Math.hypot(x, z)) / 8));
        DrainagePlan flat = DrainagePlan.solve(g, null, config(6, 12));
        DrainagePlan zero = DrainagePlan.solve(g.onSphere(0), null, config(6, 12));
        for (int k = 0; k < g.cells(); k++) {
            assertEquals(1, g.area(k));
            assertEquals(flat.catchment(k), zero.catchment(k));
        }
        assertArrayEquals(flat.orders(), zero.orders());
    }

    /** Every cell gathers its own ground's rain and all it is passed: what reaches the sea is the island's ground. */
    @Test
    void catchmentIsTheGroundUpstream() {
        DrainageGrid g = grid(4000, 32, DrainageOnTheBallTest::islands).onSphere(R);
        DrainagePlan plan = DrainagePlan.solve(g, null, config(8, 12));
        double[] passed = new double[g.cells()];
        for (int k = 0; k < g.cells(); k++) {
            int p = plan.parent(k);
            if (p >= 0) {
                passed[p] += plan.catchment(k);
            }
        }
        for (int k = 0; k < g.cells(); k++) {
            if (!plan.sea(k) && !g.sink(k)) {
                assertEquals(g.area(k) + passed[k], plan.catchment(k), 1e-3 * plan.catchment(k), "cell " + k);
            }
        }
    }

    /** The same island at 1,600 and at 8,000 out: on the ball the far one gathers about k(8000)/k(1600) of the rain. */
    @Test
    void theSameIslandNearTheRimGathersProportionallyLess() {
        DrainageGrid flat = grid(9000, 32, DrainageOnTheBallTest::islands);
        DrainageGrid ball = flat.onSphere(R);
        double[] flatMax = largest(DrainagePlan.solve(flat, null, config(8, 12)), 1600, 8000);
        double[] ballMax = largest(DrainagePlan.solve(ball, null, config(8, 12)), 1600, 8000);
        assertEquals(1, flatMax[1] / flatMax[0], 1e-6, "flat, the two islands gather alike");
        double ratio = ballMax[1] / ballMax[0];
        double expected = GlobeMap.areaScale(8000, R) / GlobeMap.areaScale(1600, R);
        double lo = GlobeMap.areaScale(8000 + ISLAND, R) / GlobeMap.areaScale(1600 - ISLAND, R);
        double hi = GlobeMap.areaScale(8000 - ISLAND, R) / GlobeMap.areaScale(1600 + ISLAND, R);
        assertTrue(ratio > lo && ratio < hi, "ratio " + ratio + " outside " + lo + ".." + hi + " (k ratio " + expected + ")");
        assertEquals(expected, ratio, 0.25 * expected);
    }

    /** The largest catchment on the islands centred at (x, 0) for each x. */
    private static double[] largest(DrainagePlan plan, int... xs) {
        DrainageGrid g = plan.grid();
        double[] out = new double[xs.length];
        for (int k = 0; k < g.cells(); k++) {
            for (int i = 0; i < xs.length; i++) {
                if (!plan.sea(k) && onIsland(g, k, xs[i], 0)) {
                    out[i] = Math.max(out[i], plan.catchment(k));
                }
            }
        }
        return out;
    }

    /**
     * Identical islands from the Wake to the Outlands: flat, their rivers reach the same order everywhere; on the
     * ball the highest Strahler order falls off toward the rim.
     */
    @Test
    void riverOrderFallsOffTowardTheRim() {
        DrainageGrid flat = grid(9763, 32, DrainageOnTheBallTest::islands);
        double[] flatOrders = meanOrders(DrainagePlan.solve(flat, null, config(10, 12)));
        double[] ballOrders = meanOrders(DrainagePlan.solve(flat.onSphere(R), null, config(10, 12)));
        assertEquals(flatOrders[0], flatOrders[2], 0.5, "flat: the same rivers everywhere");
        assertTrue(ballOrders[0] >= flatOrders[0] - 0.5, "the Wake is near flat");
        assertTrue(ballOrders[1] < ballOrders[0], "orders " + java.util.Arrays.toString(ballOrders));
        assertTrue(ballOrders[2] < ballOrders[1], "orders " + java.util.Arrays.toString(ballOrders));
        assertTrue(ballOrders[0] - ballOrders[2] >= 1, "at least one order lost by the Outlands");
    }

    /** Mean highest stream order of the whole islands within 3,000, from 4,000 to 7,000, and past 7,000. */
    private static double[] meanOrders(DrainagePlan plan) {
        DrainageGrid g = plan.grid();
        int[] orders = plan.orders();
        double[] sum = new double[3];
        int[] count = new int[3];
        int reach = g.radius() - ISLAND - 64;
        for (int cx = -reach / LATTICE * LATTICE; cx <= reach; cx += LATTICE) {
            for (int cz = -reach / LATTICE * LATTICE; cz <= reach; cz += LATTICE) {
                double r = Math.hypot(cx, cz);
                int band = r <= 3000 ? 0 : r >= 4000 && r <= 7000 ? 1 : r > 7000 ? 2 : -1;
                if (band < 0 || r > reach) {
                    continue;
                }
                int top = 0;
                int i0 = g.cellOf(cx - ISLAND);
                int j0 = g.cellOf(cz - ISLAND);
                for (int j = j0; j <= g.cellOf(cz + ISLAND); j++) {
                    for (int i = i0; i <= g.cellOf(cx + ISLAND); i++) {
                        top = Math.max(top, orders[g.index(i, j)]);
                    }
                }
                sum[band] += top;
                count[band]++;
            }
        }
        for (int b = 0; b < 3; b++) {
            assertTrue(count[b] > 0, "no islands in band " + b);
            sum[b] /= count[b];
        }
        return sum;
    }
}
