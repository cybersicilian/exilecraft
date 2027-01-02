package com.cybersicilian.exile.rules.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class WieldRulesTest {
    private static final WieldConfig CFG = WieldConfig.DEFAULTS;

    @Test
    void aComfortableGripSwingsAtFullSpeed() {
        assertSame(WieldRules.Wield.FINE, WieldRules.assess(15, 15, CFG));
        assertSame(WieldRules.Wield.FINE, WieldRules.assess(15, 60, CFG));
        assertSame(WieldRules.Wield.FINE, WieldRules.assess(0, 1, CFG));
        assertFalse(WieldRules.Wield.FINE.slowed());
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
        assertTrue(one.slowed());
    }

    @Test
    void slownessIsCapped() {
        WieldRules.Wield far = WieldRules.assess(55, 1, CFG);
        assertEquals(54, far.gap());
        assertEquals(0.5, far.attackSpeed(), 1e-9);
    }

    @Test
    void evenTheHighestRatingAlwaysLeavesACompleteSwing() {
        for (var config : new WieldConfig[]{CFG, new WieldConfig(5, 1), new WieldConfig(0, 0)}) {
            for (int rating = 1; rating <= 99; rating++) {
                double last = 0;
                for (int level = 1; level <= 99; level++) {
                    double speed = WieldRules.assess(rating, level, config).attackSpeed();
                    assertTrue(speed >= 1 - WieldConfig.LIMIT && speed <= 1 && speed >= last);
                    last = speed;
                }
                assertEquals(1, last);
            }
        }
    }

    @Test
    void configIsClamped() {
        WieldConfig odd = new WieldConfig(-1, 5);
        assertEquals(0, odd.slowPerLevel());
        assertEquals(WieldConfig.LIMIT, odd.maxSlow());
        assertFalse(WieldRules.assess(55, 1, odd).slowed());
        assertFalse(WieldRules.assess(55, 1, new WieldConfig(Double.NaN, 0.75)).slowed());
    }
}
