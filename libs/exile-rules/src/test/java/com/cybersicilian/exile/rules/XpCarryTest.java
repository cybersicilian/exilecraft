package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Fractions of a skill's XP add up across awards instead of flooring away (#1119). */
class XpCarryTest {
    @Test
    void halfPointsAddUp() {
        XpCarry c = new XpCarry();
        assertEquals(0, c.take(Skill.MINING, XpMultiplier.earned(1, 0.5, true)));
        assertEquals(1, c.take(Skill.MINING, XpMultiplier.earned(1, 0.5, true)));
        assertEquals(0, c.carried(Skill.MINING), 1e-9);
    }

    @Test
    void eachSkillCarriesItsOwn() {
        XpCarry c = new XpCarry();
        assertEquals(0, c.take(Skill.MINING, 0.5));
        assertEquals(0, c.take(Skill.LOGGING, 0.5));
        assertEquals(1, c.take(Skill.MINING, 0.5));
        assertEquals(0.5, c.carried(Skill.LOGGING), 1e-9);
    }

    @Test
    void wholePointsPassStraightThroughAndFloatErrorDoesNotEatOne() {
        XpCarry c = new XpCarry();
        assertEquals(7, c.take(Skill.MINING, 7.25));
        assertEquals(0.25, c.carried(Skill.MINING), 1e-9);
        XpCarry tenths = new XpCarry();
        long sum = 0;
        for (int i = 0; i < 10; i++) sum += tenths.take(Skill.FARMING, 0.1);
        assertEquals(1, sum);
    }

    @Test
    void nothingEarnedLeavesTheCarryAlone() {
        XpCarry c = new XpCarry();
        c.take(Skill.MINING, 0.5);
        assertEquals(0, c.take(Skill.MINING, XpMultiplier.earned(1, 0.5, false)));
        assertEquals(0.5, c.carried(Skill.MINING), 1e-9);
        assertEquals(0.5, XpMultiplier.earned(1, 0.5, false, true), 1e-9);
    }
}
