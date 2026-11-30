package com.cybersicilian.exile_scp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_scp.carbuncle.CarbuncleRules;
import org.junit.jupiter.api.Test;

class CarbuncleRulesTest {
    @Test
    void reachIsANarrowConeBelowTheMouth() {
        assertTrue(CarbuncleRules.inReach(0, -3, 0), "straight below");
        assertTrue(CarbuncleRules.inReach(0.5, -0.5, 0), "just under the mouth, a little aside");
        assertFalse(CarbuncleRules.inReach(1.5, -0.5, 0), "too far aside near the mouth");
        assertTrue(CarbuncleRules.inReach(1.5, -4, 0), "the cone widens lower down");
        assertFalse(CarbuncleRules.inReach(0, -5.5, 0), "below the reach");
        assertFalse(CarbuncleRules.inReach(0, 1, 0), "above the mouth");
    }

    @Test
    void onlyAFreeCrouchingMeleeHitIsAStomp() {
        assertTrue(CarbuncleRules.isStomp(true, true, false));
        assertFalse(CarbuncleRules.isStomp(false, true, false), "standing");
        assertFalse(CarbuncleRules.isStomp(true, false, false), "an arrow is not a stomp");
        assertFalse(CarbuncleRules.isStomp(true, true, true), "the held one can't stomp");
    }

    @Test
    void theGripBitesHarderAtTheMouth() {
        assertEquals(CarbuncleRules.GRIP_DAMAGE, CarbuncleRules.gripDamage(3));
        assertEquals(CarbuncleRules.GRIP_DAMAGE * CarbuncleRules.MOUTH_MULTIPLIER, CarbuncleRules.gripDamage(0.5));
    }
}
