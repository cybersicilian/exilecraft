package com.cybersicilian.exile_wilderness.geo.drainage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LavaPlanTest {
    /** A dry cone (no streams), its summit 50 over the sea: one vent at the top. */
    private static DrainagePlan cone() {
        DrainageGrid g = DrainageTest.grid(400, 16, DrainageTest::cone);
        return DrainagePlan.solve(g, null, DrainageTest.config(100_000, 12));
    }

    private static LavaConfig config(int maxCells) {
        LavaConfig d = LavaConfig.DEFAULT;
        return new LavaConfig(true, d.ventRise(), 1.0, d.ventSpacing(), 3, Math.min(d.minCells(), maxCells), maxCells,
                d.minHalf(), d.maxHalf(), d.spread(), d.depth(), d.scorch(), d.wind());
    }

    @Test
    void noVentBiomeNoLava() {
        LavaPlan lava = LavaPlan.solve(cone(), k -> false, config(12), 7);
        assertTrue(lava.flows().isEmpty());
        assertEquals(0, lava.vents());
    }

    @Test
    void flowsRunDownAndNeverShareCells() {
        DrainagePlan plan = cone();
        LavaPlan lava = LavaPlan.solve(plan, k -> true, config(12), 7);
        assertEquals(1, lava.vents(), "a cone has one summit");
        assertTrue(lava.flows().size() >= 1 && lava.flows().size() <= 3);
        Set<Integer> seen = new HashSet<>();
        int vent = lava.flows().get(0).cells()[0];
        for (LavaPlan.Flow f : lava.flows()) {
            assertEquals(vent, f.cells()[0], "every flow leaves from the vent");
            for (int i = 1; i < f.cells().length; i++) {
                assertTrue(f.levels()[i] <= f.levels()[i - 1], "lava rises in flow " + f.id());
                assertTrue(seen.add(f.cells()[i]), "two flows share cell " + f.cells()[i]);
                assertFalse(plan.wet(f.cells()[i]), "lava over water");
            }
        }
    }

    @Test
    void aLongFlowIsQuenchedAtTheSea() {
        DrainagePlan plan = cone();
        LavaPlan lava = LavaPlan.solve(plan, k -> true, config(500), 7);
        LavaPlan.Flow f = lava.flows().get(0);
        assertEquals(LavaPlan.End.QUENCHED, f.end());
        assertTrue(f.next() >= 0 && (plan.sea(f.next()) || plan.wet(f.next())));
    }

    @Test
    void theSameSeedLaysTheSameLava() {
        DrainagePlan plan = cone();
        LavaPlan a = LavaPlan.solve(plan, k -> true, config(12), 11);
        LavaPlan b = LavaPlan.solve(plan, k -> true, config(12), 11);
        assertEquals(a.flows().size(), b.flows().size());
        for (int i = 0; i < a.flows().size(); i++) {
            assertEquals(java.util.Arrays.toString(a.flows().get(i).cells()), java.util.Arrays.toString(b.flows().get(i).cells()));
        }
    }
}
