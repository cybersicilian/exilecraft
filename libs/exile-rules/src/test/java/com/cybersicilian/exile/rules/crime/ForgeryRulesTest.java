package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ForgeryRulesTest {
    @Test
    void aBetterHandPassesMoreOftenAndGraverHeatLess() {
        assertEquals(0.30, ForgeryRules.chance(0, 0, 1, false), 1e-9);
        assertTrue(ForgeryRules.chance(19, 0, 1, false) < ForgeryRules.chance(20, 0, 1, false) - 0.14, "Steady Hand is a step");
        assertTrue(ForgeryRules.chance(50, 0, 1, false) > ForgeryRules.chance(50, 0, 4, false));
        assertEquals(0.95, ForgeryRules.chance(99, 0.3, 1, false), 1e-9);
        assertEquals(0.05, ForgeryRules.chance(-5, -1, 9, false), 1e-9, "clamped inputs, floor of one in twenty");
    }

    @Test
    void aMasterworkAlwaysPasses() {
        assertEquals(1.0, ForgeryRules.chance(0, 0, 5, true), 1e-9);
    }

    @Test
    void aPardonNeedsTheHandAndLightHeat() {
        assertEquals(ForgeryRules.Use.PASS, ForgeryRules.worksAs(69, 1));
        assertEquals(ForgeryRules.Use.PARDON, ForgeryRules.worksAs(70, 2));
        assertEquals(ForgeryRules.Use.PASS, ForgeryRules.worksAs(99, 3));
    }

    @Test
    void fraudWeighsWithTheHeatItTriedToHide() {
        assertEquals(100, ForgeryRules.fraudWorth(1));
        assertEquals(500, ForgeryRules.fraudWorth(7));
        assertEquals(1, ForgeryRules.trainLevel(0));
        assertEquals(5, ForgeryRules.trainLevel(8));
    }

    @Test
    void aSealAndAgedInkHelpAndAMasterworkStillAlwaysPasses() {
        ForgeryRules.Marks plain = ForgeryRules.Marks.NONE, sealed = new ForgeryRules.Marks(true, false, false, false),
                both = new ForgeryRules.Marks(true, true, false, false);
        assertEquals(ForgeryRules.chance(30, 0, 2, false), ForgeryRules.chance(30, 0, 2, plain), 1e-9);
        assertEquals(ForgeryRules.chance(30, 0, 2, plain) + 0.10, ForgeryRules.chance(30, 0, 2, sealed), 1e-9);
        assertEquals(ForgeryRules.chance(30, 0, 2, plain) + 0.15, ForgeryRules.chance(30, 0, 2, both), 1e-9);
        assertEquals(0.95, ForgeryRules.chance(99, 0.3, 1, both), 1e-9, "still capped");
        assertEquals(1.0, ForgeryRules.chance(0, 0, 5, new ForgeryRules.Marks(false, false, false, true)), 1e-9);
        assertEquals(ForgeryRules.chance(40, 0.1, 1, sealed), ForgeryRules.writChance(40, 0.1, sealed), 1e-9);
    }

    @Test
    void aConfessionClearsGraveHeatAndAWritOfTitleOutranksBoth() {
        ForgeryRules.Marks confession = new ForgeryRules.Marks(false, false, true, false);
        assertEquals(ForgeryRules.Use.PASS, ForgeryRules.worksAs(65, 5, ForgeryRules.Marks.NONE));
        assertEquals(ForgeryRules.Use.PARDON, ForgeryRules.worksAs(65, 5, confession));
        assertEquals(ForgeryRules.Use.PATENT, ForgeryRules.worksAs(99, 5, ForgeryRules.Marks.NONE));
        assertEquals(42L * 24000L, ForgeryRules.PATENT_TICKS);
        assertEquals(100, ForgeryRules.writFraud(12));
        assertEquals(640, ForgeryRules.writFraud(640));
    }
}
