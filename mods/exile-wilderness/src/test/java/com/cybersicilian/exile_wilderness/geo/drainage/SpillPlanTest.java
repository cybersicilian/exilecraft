package com.cybersicilian.exile_wilderness.geo.drainage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SpillPlanTest {
    /** A stream three wide running east along z 1..3 of a 30 x 5 box, its water top from each x's level. */
    private static Channel.Columns strip(int... levels) {
        Channel.Columns c = new Channel.Columns(0, 0, levels.length, 5);
        for (int z = 1; z <= 3; z++) {
            for (int x = 0; x < levels.length; x++) {
                c.level[c.index(x, z)] = levels[x];
            }
        }
        return c;
    }

    private static int[] row(SpillPlan s, Channel.Columns c, int z) {
        int[] out = new int[c.w];
        for (int x = 0; x < c.w; x++) {
            out[x] = s.amount()[c.index(x, z)];
        }
        return out;
    }

    @Test
    void aOneBlockStepRunsOnAsASheetThinningABlockAtATime() {
        Channel.Columns c = strip(65, 65, 65, 64, 64, 64, 64, 64, 64, 64, 64, 64);
        SpillPlan s = SpillPlan.of(c);
        assertEquals("[0, 0, 0, 7, 6, 5, 4, 3, 2, 1, 0, 0]", java.util.Arrays.toString(row(s, c, 2)));
        assertEquals(0, s.amount()[c.index(5, 0)], "nothing spills onto the dry bank");
    }

    @Test
    void aTallerStepFallsAndItsLandingRunsOn() {
        Channel.Columns c = strip(68, 68, 64, 64, 64, 64, 64, 64, 64, 64, 64);
        SpillPlan s = SpillPlan.of(c);
        assertEquals("[0, 0, 8, 7, 6, 5, 4, 3, 2, 1, 0]", java.util.Arrays.toString(row(s, c, 2)));
        assertEquals(68, s.from()[c.index(2, 2)], "the curtain falls from the upper water's top");
    }

    @Test
    void aSheetStopsAtTheNextStepDown() {
        Channel.Columns c = strip(66, 65, 65, 65, 64, 64, 64);
        SpillPlan s = SpillPlan.of(c);
        assertEquals("[0, 7, 6, 5, 7, 6, 5]", java.util.Arrays.toString(row(s, c, 2)));
    }
}
