package com.cybersicilian.exile_wilderness.geo.drainage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.geo.Seeded;
import org.junit.jupiter.api.Test;

class ReachTest {
    /** A V-shaped valley winding along z = 20 sin(x / 40), its floor at 70, its sides rising half a block a block. */
    private static double floor(double x) {
        return 20 * Math.sin(x / 40);
    }

    private static final TerrainLattice VALLEY = new TerrainLattice(
            (x, z, guess) -> 70 + (int) Math.round(Math.abs(z - floor(x)) * 0.5));

    @Test
    void followsTheValleyFloor() {
        double[] a = {0, floor(0)};
        double[] b = {120, floor(120)};
        Reach r = Reach.fit(a, b, 70, 70, 2, 2, 1, 7, 0, VALLEY);
        double off = 0;
        double straight = 0;
        for (int i = 0; i < r.x.length; i++) {
            off += Math.abs(r.z[i] - floor(r.x[i]));
            straight += Math.abs(a[1] + (b[1] - a[1]) * r.x[i] / b[0] - floor(r.x[i]));
        }
        off /= r.x.length;
        straight /= r.x.length;
        assertTrue(off < 4, "strays " + off + " blocks from the valley floor on average");
        assertTrue(off < straight / 2, "no closer to the floor (" + off + ") than the straight line (" + straight + ")");
    }

    @Test
    void waterStepsDownWithTheLandAndNeverRises() {
        // A rough slope falling a block every five toward +x.
        TerrainLattice slope = new TerrainLattice((x, z, guess) -> 100 - x / 5
                + (int) (Seeded.unit(Seeded.hash(9, x, z, 1)) * 3));
        Reach r = Reach.fit(new double[] {0, 0}, new double[] {80, 30}, 100, 82, 2, 3, 1, 11, 0, slope);
        int n = r.level.length;
        assertTrue(r.level[0] <= 100);
        assertEquals(82, r.level[n - 1]);
        int steps = 0;
        for (int i = 1; i < n; i++) {
            assertTrue(r.level[i] <= r.level[i - 1], "water rises at sample " + i);
            steps += r.level[i] < r.level[i - 1] ? 1 : 0;
        }
        assertTrue(steps >= 5, "the water should step down the slope, not drop at once: " + steps + " steps");
    }

    @Test
    void waterNeverRisesFromAnyCellToTheSea() {
        DrainageGrid g = DrainageTest.grid(400, 16, DrainageTest::crater);
        Channel ch = new Channel(DrainagePlan.solve(g, null, DrainageTest.config(4, 40)), 42);
        DrainagePlan plan = ch.plan();
        int checked = 0;
        for (int c = 0; c < g.cells(); c++) {
            int p = plan.parent(c);
            if (!plan.wet(c) || p < 0 || plan.sea(p)) {
                continue;
            }
            Reach[] here = ch.reaches(c);
            Reach out = here[here.length - 1];
            for (int k = 0; k < here.length - 1; k++) {
                Reach in = here[k];
                assertTrue(out.level[0] <= in.level[in.level.length - 1], "water rises at the node of " + c);
            }
            Reach next = null;
            for (Reach r : ch.reaches(p)) {
                next = r.owner == c ? r : next;
            }
            assertTrue(next != null, "cell " + p + " has no reach in from " + c);
            assertTrue(next.level[0] <= out.level[out.level.length - 1], "water rises from " + c + " into " + p);
            checked++;
        }
        assertTrue(checked > 0);
    }

    private static final TerrainLattice FLAT = new TerrainLattice((x, z, guess) -> 70);

    /** The bank the reach leaves at {x, z}, painted over a box around the whole reach. */
    private static Channel.Columns paint(Reach r) {
        Channel.Columns cols = new Channel.Columns(-40, -60, 200, 120);
        r.stamp(cols);
        cols.shapeBanks();
        return cols;
    }

    @Test
    void aStraightRunsSidesRiseAboutABlockABlock() {
        Reach r = Reach.fit(new double[] {0, 0}, new double[] {120, 0}, 70, 70, 3, 3, 0, 5, 0, FLAT);
        Channel.Columns cols = paint(r);
        for (int x = 30; x <= 90; x += 10) {
            int last = 0;
            for (int z = 4; z <= 14; z++) { // the water reaches z = 3 (half-width 3, wandering a quarter)
                int k = cols.index(x, z);
                if (cols.level[k] != DrainagePlan.DRY) {
                    continue;
                }
                int rise = cols.bank[k] - 70;
                int out = cols.off[k];
                assertTrue(rise >= 1 && rise >= last, "the side falls toward the stream at " + x + ", " + z);
                assertTrue(rise <= Math.round(out * 1.45) + 1 && rise >= Math.round(out * 0.85) - 1,
                        "rises " + rise + " over " + out + " blocks at " + x + ", " + z);
                last = rise;
            }
        }
    }

    @Test
    void aBendCutsItsOutsideAndLaysAFloodplainInside() {
        Reach r = Reach.fit(new double[] {0, 0}, new double[] {120, 0}, 70, 70, 3, 3, 1.5, 5, 0, FLAT);
        Channel.Columns cols = paint(r);
        int checked = 0;
        for (int i = r.x.length / 4; i < r.x.length * 3 / 4; i++) { // clear of the ends, where the winding eases in
            if (Math.abs(r.bend[i]) < 0.8) {
                continue;
            }
            double side = Math.signum(r.bend[i]);
            double d = r.half[i] + 3;
            int inner = cols.index((int) Math.floor(r.x[i] - side * r.tz[i] * d), (int) Math.floor(r.z[i] + side * r.tx[i] * d));
            int outer = cols.index((int) Math.floor(r.x[i] + side * r.tz[i] * d), (int) Math.floor(r.z[i] - side * r.tx[i] * d));
            if (cols.level[inner] != DrainagePlan.DRY || cols.level[outer] != DrainagePlan.DRY) {
                continue; // another stretch of the stream lies there
            }
            assertTrue(cols.bank[inner] <= 71, "the inside of the bend at sample " + i + " stands " + (cols.bank[inner] - 70));
            assertTrue(cols.bank[outer] >= 74, "the outside of the bend at sample " + i + " stands " + (cols.bank[outer] - 70));
            checked++;
        }
        assertTrue(checked > 10, "only " + checked + " sharp bends");
    }

    @Test
    void aTallFallLandsInAPoolWiderThanTheStream() {
        TerrainLattice cliff = new TerrainLattice((x, z, guess) -> x < 60 ? 80 : 70);
        Reach r = Reach.fit(new double[] {0, 0}, new double[] {120, 0}, 80, 70, 2, 2, 0, 3, 0, cliff);
        int fall = -1;
        for (int i = 1; i < r.level.length && fall < 0; i++) {
            fall = r.level[i - 1] - r.level[i] >= 3 ? i : -1;
        }
        assertTrue(fall > 0, "no fall");
        double widest = 0;
        for (int i = fall; i < Math.min(r.half.length, fall + 20); i++) {
            widest = Math.max(widest, r.half[i]);
        }
        assertTrue(widest > r.half[fall - 1] * 1.3, "the pool is " + widest + " across the half, the stream " + r.half[fall - 1]);
        assertTrue(r.depth[fall + 2] >= 4, "the pool is only " + r.depth[fall + 2] + " deep");
    }
}
