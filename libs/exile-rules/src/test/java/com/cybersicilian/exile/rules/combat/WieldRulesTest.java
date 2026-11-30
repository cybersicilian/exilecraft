package com.cybersicilian.exile.rules.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class WieldRulesTest {
    private static final WieldConfig CFG = WieldConfig.DEFAULTS;

    @Test
    void atOrAboveTheRequiredLevelIsFine() {
        assertSame(WieldRules.Wield.FINE, WieldRules.assess(15, 15, CFG));
        assertSame(WieldRules.Wield.FINE, WieldRules.assess(15, 60, CFG));
        assertSame(WieldRules.Wield.FINE, WieldRules.assess(0, 1, CFG));
        assertFalse(WieldRules.Wield.FINE.underskilled());
        assertEquals(0.0, WieldRules.Wield.FINE.speedModifier());
    }

    @Test
    void slowerTheFurtherUnder() {
        WieldRules.Wield one = WieldRules.assess(6, 5, CFG);
        WieldRules.Wield four = WieldRules.assess(9, 5, CFG);
        assertEquals(1, one.gap());
        assertEquals(0.975, one.attackSpeed(), 1e-9);
        assertEquals(0.9, four.attackSpeed(), 1e-9);
        assertTrue(four.attackSpeed() < one.attackSpeed());
        assertEquals(-0.1, four.speedModifier(), 1e-9);
        assertTrue(one.underskilled());
    }

    @Test
    void slownessIsCapped() {
        WieldRules.Wield far = WieldRules.assess(55, 1, CFG);
        assertEquals(54, far.gap());
        assertEquals(0.5, far.attackSpeed(), 1e-9);
    }

    @Test
    void anyGapSwitchesEffectsOffByDefault() {
        assertTrue(WieldRules.assess(2, 1, CFG).effectsOff());
        assertFalse(WieldRules.assess(1, 1, CFG).effectsOff());
    }

    @Test
    void graceKeepsEffectsForASmallGapButStillSlows() {
        WieldConfig grace = new WieldConfig(0.025, 0.5, 3);
        WieldRules.Wield w = WieldRules.assess(4, 1, grace);
        assertFalse(w.effectsOff());
        assertTrue(w.attackSpeed() < 1.0);
        assertTrue(WieldRules.assess(5, 1, grace).effectsOff());
    }

    @Test
    void configIsClamped() {
        WieldConfig odd = new WieldConfig(-1, 5, -2);
        assertEquals(0, odd.slowPerLevel());
        assertEquals(1, odd.maxSlow());
        assertEquals(0, odd.effectsGrace());
    }
}
