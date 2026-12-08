package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class CutPlanTest {
    @Test
    void aPlanSharesTheWholeLog() {
        for (CutPlan plan : CutPlan.values()) {
            for (int planks = 0; planks <= 12; planks++) {
                assertEquals(planks, Arrays.stream(plan.split(planks)).sum(), plan + " of " + planks);
            }
        }
    }

    @Test
    void theSharesFollowThePlan() {
        assertArrayEquals(new int[] {6, 0, 0}, CutPlan.BOARDS.split(6));
        assertArrayEquals(new int[] {0, 6, 0}, CutPlan.SLABS.split(6));
        assertArrayEquals(new int[] {0, 0, 6}, CutPlan.STICKS.split(6));
        assertArrayEquals(new int[] {4, 1, 1}, CutPlan.MIXED.split(6), "the remainder stays planks");
        assertArrayEquals(new int[] {0, 0, 0}, CutPlan.MIXED.split(0));
    }

    @Test
    void theMillSawsAsTheCrankMillDoes() {
        assertEquals(6, Lumber.LUMBER_MILL.yield(4), "six planks' worth where the grid gives four");
        assertEquals(0, Lumber.LUMBER_MILL.strokes(), "it runs on its own");
        assertEquals(1, Lumber.LUMBER_MILL.byproducts(), "sawdust");
        assertTrue(CutPlan.MIXED.cuts(CutPlan.Product.STICKS));
        assertFalse(CutPlan.BOARDS.cuts(CutPlan.Product.SLABS));
        assertEquals(CutPlan.BOARDS, CutPlan.of(CutPlan.values().length));
    }
}
