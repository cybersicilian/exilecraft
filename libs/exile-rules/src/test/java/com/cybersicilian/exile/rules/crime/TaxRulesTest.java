package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TaxRulesTest {
    @Test
    void aTitheFallsShortByWhatWasOwedAndNotSent() {
        assertEquals(200, TaxRules.titheDue(2000, 100));
        assertEquals(0, TaxRules.shortfall(2000, 100, 200));
        assertEquals(150, TaxRules.shortfall(2000, 100, 50));
        assertEquals(0, TaxRules.shortfall(2000, 100, 900), "overpaying is no dodge");
        assertEquals(0, TaxRules.shortfall(-5, 100, 0));
    }

    @Test
    void aBiggerDodgeIsAHarderAct() {
        assertEquals(1, TaxRules.level(10));
        assertEquals(3, TaxRules.level(350));
        assertEquals(8, TaxRules.level(100_000));
    }

    @Test
    void theBorderWaitsForAPostAndAsksNothingWhereOneJudged() {
        assertFalse(TaxRules.offRoad(1000, 1100, null), "still waiting for a post to look");
        assertTrue(TaxRules.offRoad(1000, 1200, null));
        assertFalse(TaxRules.offRoad(1000, 1200, 1150L), "a post judged it after the crossing");
        assertFalse(TaxRules.offRoad(1000, 1200, 700L), "a post passed them just before the border");
        assertTrue(TaxRules.offRoad(1000, 1200, 300L), "an old pass is spent");
    }

    @Test
    void aGiftFromTheTownsBooksCountsDoubleAgainstItsToll() {
        assertEquals(new TaxRules.Gift(0, 40), TaxRules.gift(40, 0), "nothing on the books: the toll stands");
        assertEquals(new TaxRules.Gift(20, 0), TaxRules.gift(40, 500), "no more is given than covers the toll");
        assertEquals(new TaxRules.Gift(5, 30), TaxRules.gift(40, 5));
        assertEquals(new TaxRules.Gift(21, 0), TaxRules.gift(41, 500), "an odd toll rounds the gift up, never the purse");
        assertEquals(new TaxRules.Gift(0, 0), TaxRules.gift(0, 500));
        assertEquals(new TaxRules.Gift(0, 40), TaxRules.gift(40, -9));
    }
}
