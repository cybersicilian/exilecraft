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
}
