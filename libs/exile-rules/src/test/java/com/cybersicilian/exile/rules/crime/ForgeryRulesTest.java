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
}
