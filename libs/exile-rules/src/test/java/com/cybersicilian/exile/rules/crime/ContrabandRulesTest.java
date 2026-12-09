package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The numbers of the smuggler's trade (#2720): what a fence pays, the week's want, the road. */
class ContrabandRulesTest {
    @Test
    void aFencePaysAPremiumAndMoreForTheWantedGood() {
        assertEquals(125, ContrabandRules.fencePays(100, false));
        assertEquals(200, ContrabandRules.fencePays(100, true));
        assertEquals(0, ContrabandRules.fencePays(-5, false));
    }

    @Test
    void theWantedGoodHoldsAllWeekAndStaysInRange() {
        int first = ContrabandRules.wanted(42, 14, 5);
        for (long d = 14; d < 21; d++) assertEquals(first, ContrabandRules.wanted(42, d, 5));
        for (long d = 0; d < 400; d++) {
            int w = ContrabandRules.wanted(d * 31, d, 3);
            assertTrue(w >= 0 && w < 3);
        }
        assertEquals(-1, ContrabandRules.wanted(1, 1, 0));
    }

    @Test
    void theRoadIsYoursAfterTenRuns() {
        assertFalse(ContrabandRules.roadOwned(9));
        assertTrue(ContrabandRules.roadOwned(10));
    }
}
