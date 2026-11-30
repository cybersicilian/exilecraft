package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** The skill-XP multiplier, and the lich's version of it with bodily needs off (#669). */
class XpMultiplierTest {
    static final RulesConfig CFG = RulesConfig.DEFAULTS;

    @Test
    void mealsTimesHomeClamped() {
        assertEquals(3.0, XpMultiplier.of(1.5, 2.0, CFG), 1e-9);
        assertEquals(CFG.multiplierMin(), XpMultiplier.of(0.1, 1.0, CFG), 1e-9);
        assertEquals(CFG.multiplierMax(), XpMultiplier.of(10, 10, CFG), 1e-9);
    }

    @Test
    void needsOffTakesTheHomeAlone() {
        double home = 2.5;
        for (double meals : new double[] {0.1, 0.5, 1.0, 1.5, 3.0}) {
            assertEquals(home, XpMultiplier.of(meals, home, true, CFG), 1e-9, "meals " + meals);
        }
        assertEquals(XpMultiplier.of(1.5, home, CFG), XpMultiplier.of(1.5, home, false, CFG), 1e-9);
        // a lich with no home sits at neutral, not at the starving floor
        assertEquals(XpMultiplier.NEUTRAL, XpMultiplier.of(0.1, 1.0, true, CFG), 1e-9);
        // the clamp still holds
        assertEquals(CFG.multiplierMax(), XpMultiplier.of(0.1, 100, true, CFG), 1e-9);
    }

    @Test
    void needsOffStillEarnsAtZeroCalories() {
        assertEquals(0, XpMultiplier.award(100, 2.0, false, false));
        assertEquals(200, XpMultiplier.award(100, 2.0, false, true));
        assertEquals(200, XpMultiplier.award(100, 2.0, true, false));
        assertEquals(0, XpMultiplier.award(0, 2.0, false, true));
    }
}
