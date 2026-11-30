package com.cybersicilian.exile.rules.units;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class XpPriceTest {
    @Test
    void vanillasCurve() {
        assertEquals(0, XpPrice.pointsForLevel(0));
        assertEquals(352, XpPrice.pointsForLevel(16));
        assertEquals(1395, XpPrice.pointsForLevel(30));
        assertEquals(30, XpPrice.levelsFromZero(1395), 1e-9);
        assertEquals(3.0 / 7, XpPrice.levelsFromZero(3), 1e-9); // 3 of the 7 points to level 1
    }

    @Test
    void levelsAreTheirOwnPrice() {
        assertEquals(30, XpPrice.lendLevels(30));
        assertEquals(0, XpPrice.lendLevels(-4));
        assertEquals(3, XpPrice.forLevels(3));
        assertEquals(0, XpPrice.forLevels(-3));
    }

    @Test
    void pointsArePricedFromZeroRoundedUp() {
        // Apotheosis charges a level cost as the points of that many levels from zero: the price is the level cost.
        assertEquals(5, XpPrice.forPoints((int) XpPrice.pointsForLevel(5)));
        assertEquals(30, XpPrice.forPoints((int) XpPrice.pointsForLevel(30)));
        assertEquals(1, XpPrice.forPoints(1));
        assertEquals(0, XpPrice.forPoints(0));
        // Apothic Enchanting's table charges the top three levels at its level 30 requirement (107 + 102 + 97 - 1).
        assertEquals(15, XpPrice.forPoints(305));
    }
}
