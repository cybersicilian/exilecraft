package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RoadRulesTest {
    @Test
    void aRoadIsFearedNearTheHoldUpForAWeek() {
        assertTrue(RoadRules.feared(10, 10, 0));
        assertTrue(RoadRules.feared(10, 16, RoadRules.FEARED_REACH));
        assertFalse(RoadRules.feared(10, 17, 0), "a week on, the road is walked as before");
        assertFalse(RoadRules.feared(10, 12, RoadRules.FEARED_REACH + 1), "another region has not heard");
        assertFalse(RoadRules.feared(10, 9, 0), "not before it happened");
    }

    @Test
    void aFearedRoadDoublesTheCompanyAndNobodyWalksItAlone() {
        assertEquals(0, RoadRules.escorted(0, false));
        assertEquals(3, RoadRules.escorted(3, false));
        assertEquals(6, RoadRules.escorted(3, true));
        assertEquals(1, RoadRules.escorted(0, true), "a lone peddler takes one rider");
        assertEquals(0, RoadRules.escorted(-2, false));
    }
}
