package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FenceRulesTest {
    @Test
    void aNoviceGetsHalfTheHonestPrice() {
        assertEquals(50, FenceRules.pays(100, 0, 0, 0, 0));
    }

    @Test
    void regularHalvesTheCut() {
        assertEquals(FenceRules.CUT, FenceRules.cut(FenceRules.REGULAR - 1, 0));
        assertEquals(FenceRules.CUT / 2, FenceRules.cut(FenceRules.REGULAR, 0));
        assertEquals(75, FenceRules.pays(100, FenceRules.REGULAR, 0, 0, 0));
    }

    @Test
    void theCutBonusTakesItsShareOffTheCut() {
        assertEquals(0.35, FenceRules.cut(0, 0.3), 1e-9);
        assertEquals(65, FenceRules.pays(100, 0, 0.3, 0, 0));
    }

    @Test
    void liftedGoodsSellForMoreAtPickpocketing99() {
        long plain = FenceRules.pays(1000, 0, 0, 0, 0);
        long lifted = FenceRules.pays(1000, 0, 0, 0, 0.2);
        assertEquals(600, lifted);
        assertTrue(lifted > plain);
    }

    @Test
    void aFenceNeverPaysMoreThanAnHonestShop() {
        assertEquals(100, FenceRules.pays(100, 99, 0.3, 0.2, 0.2));
        assertEquals(100, FenceRules.pays(100, 99, 1, 1, 1));
    }

    @Test
    void goodsNobodyHonestBuysFetchNothing() {
        assertEquals(0, FenceRules.pays(0, 99, 0.3, 0.2, 0.2));
        assertEquals(1, FenceRules.pays(1, 0, 0, 0, 0), "at least a copper for anything with a price");
    }

    @Test
    void washWaitsForFencing45AndCostsAQuarter() {
        assertFalse(FenceRules.washes(FenceRules.WASH - 1));
        assertTrue(FenceRules.washes(FenceRules.WASH));
        assertEquals(250, FenceRules.washFee(1000));
        assertEquals(FenceRules.WASH_LEAST, FenceRules.washFee(0));
    }

    @Test
    void aFenceComesToATownWithEnoughCrime() {
        assertFalse(FenceRules.arrives(false, 100), "a village gets no fence");
        assertFalse(FenceRules.arrives(true, FenceRules.CRIMES_TO_ARRIVE - 1));
        assertTrue(FenceRules.arrives(true, FenceRules.CRIMES_TO_ARRIVE));
    }

    @Test
    void outOfRangeBonusesAreClamped() {
        assertEquals(FenceRules.pays(100, 0, 0, 0, 0), FenceRules.pays(100, 0, -1, -1, -1));
    }

    @Test
    void goodsWithNoMarketArePricedByRarity() {
        assertEquals(2, FenceRules.unlisted(0));
        assertEquals(150, FenceRules.unlisted(3));
        assertEquals(150, FenceRules.unlisted(9), "past epic counts as epic");
        assertEquals(2, FenceRules.unlisted(-1));
    }

    @Test
    void aSalesLevelIsItsCopperByHundredsUpToEight() {
        assertEquals(0, FenceRules.saleLevel(99));
        assertEquals(3, FenceRules.saleLevel(350));
        assertEquals(8, FenceRules.saleLevel(1_000_000));
        assertEquals(0, FenceRules.saleLevel(-5));
    }
}
