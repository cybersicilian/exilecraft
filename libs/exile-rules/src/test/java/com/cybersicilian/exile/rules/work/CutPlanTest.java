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
        assertArrayEquals(new int[] {6, 0, 0, 0}, CutPlan.BOARDS.split(6));
        assertArrayEquals(new int[] {0, 6, 0, 0}, CutPlan.SLABS.split(6));
        assertArrayEquals(new int[] {0, 0, 6, 0}, CutPlan.STICKS.split(6));
        assertArrayEquals(new int[] {4, 1, 1, 0}, CutPlan.MIXED.split(6), "the remainder stays planks");
        assertArrayEquals(new int[] {0, 0, 0, 6}, CutPlan.BEAMS.split(6));
        assertArrayEquals(new int[] {0, 0, 0, 0}, CutPlan.MIXED.split(0));
    }

    @Test
    void theGraderSendsShortEndsToParts() {
        assertEquals(new CutPlan.Grade(3, 0), CutPlan.grade(6, CutPlan.BEAM_PLANKS), "a six-plank log is three beams");
        assertEquals(new CutPlan.Grade(1, 1), CutPlan.grade(3, CutPlan.BEAM_PLANKS), "the odd plank is an offcut");
        assertEquals(new CutPlan.Grade(0, 1), CutPlan.grade(1, CutPlan.BEAM_PLANKS), "too short for a beam");
        assertEquals(new CutPlan.Grade(0, 0), CutPlan.grade(0, CutPlan.BEAM_PLANKS));
        assertEquals(new CutPlan.Grade(5, 0), CutPlan.grade(5, 1), "a one-plank piece leaves no offcut");
        for (int share = 0; share <= 12; share++) {
            CutPlan.Grade g = CutPlan.grade(share, CutPlan.BEAM_PLANKS);
            assertEquals(share, g.whole() * CutPlan.BEAM_PLANKS + g.offcuts(), "grading loses no wood of " + share);
        }
    }

    @Test
    void theDebarkerPeelsOnlyBarkedLogs() {
        assertEquals(CutPlan.BARK_PER_LOG, CutPlan.bark(false));
        assertEquals(0, CutPlan.bark(true), "a stripped log has no bark left");
        assertTrue(CutPlan.BARK_PER_LOG > 0);
    }

    @Test
    void theMillSawsAsTheCrankMillDoes() {
        assertEquals(6, Lumber.LUMBER_MILL.yield(4), "six planks' worth where the grid gives four");
        assertEquals(0, Lumber.LUMBER_MILL.strokes(), "it runs on its own");
        assertEquals(1, Lumber.LUMBER_MILL.byproducts(), "sawdust");
        assertTrue(CutPlan.MIXED.cuts(CutPlan.Product.STICKS));
        assertFalse(CutPlan.BOARDS.cuts(CutPlan.Product.SLABS));
        assertEquals(CutPlan.BOARDS, CutPlan.of(CutPlan.values().length));
        assertEquals(3, CutPlan.MIXED.ordinal(), "a saved plan option keeps its meaning: beams come after mixed");
        assertTrue(CutPlan.BEAMS.cuts(CutPlan.Product.BEAMS));
        assertFalse(CutPlan.MIXED.cuts(CutPlan.Product.BEAMS));
    }
}
