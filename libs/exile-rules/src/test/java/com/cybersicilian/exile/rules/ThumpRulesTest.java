package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ThumpRulesTest {
    @Test
    void goodThumpRaisesTheOddsAndTheBonusAddsCappedAtOne() {
        assertEquals(0.1, ThumpRules.chance(false, 0), 1e-9);
        assertEquals(1 / 3.0, ThumpRules.chance(true, 0), 1e-9);
        assertEquals(1 / 3.0 + 0.3, ThumpRules.chance(true, 0.3), 1e-9);
        assertEquals(1, ThumpRules.chance(true, 5));
        assertEquals(0, ThumpRules.chance(false, -1));
    }

    @Test
    void spiteCountsOnlyASecondPopWithinADay() {
        assertFalse(ThumpRules.brokeTwiceInADay(ThumpRules.NEVER, 100));
        assertTrue(ThumpRules.brokeTwiceInADay(100, 100 + ThumpRules.DAY));
        assertFalse(ThumpRules.brokeTwiceInADay(100, 101 + ThumpRules.DAY));
        assertFalse(ThumpRules.brokeTwiceInADay(500, 100));
    }

    @Test
    void theRattleRisesToTheLimitAndNoFurther() {
        assertEquals(ThumpRules.STILL_PITCH, ThumpRules.rattlePitch(0, 256));
        assertEquals(1.25f, ThumpRules.rattlePitch(-128, 256), 1e-6);
        assertEquals(ThumpRules.LIMIT_PITCH, ThumpRules.rattlePitch(256, 256));
        assertEquals(ThumpRules.LIMIT_PITCH, ThumpRules.rattlePitch(512, 256));
        assertEquals(ThumpRules.LIMIT_PITCH, ThumpRules.rattlePitch(10, 0));
    }
}
