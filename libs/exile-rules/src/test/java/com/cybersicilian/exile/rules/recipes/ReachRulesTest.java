package com.cybersicilian.exile.rules.recipes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ReachRulesTest {
    private static final ReachRules.Config CFG = ReachRules.Config.DEFAULTS;

    @Test
    void atOrAboveTheLevelNeverBotches() {
        assertSame(ReachRules.Reach.FINE, ReachRules.assess(10, 10, CFG));
        assertSame(ReachRules.Reach.FINE, ReachRules.assess(10, 40, CFG));
        assertFalse(ReachRules.Reach.FINE.reaching());
        assertFalse(ReachRules.Reach.FINE.botches(0.0));
        assertEquals(1.0, ReachRules.Reach.FINE.costFactor(), 1e-9);
    }

    @Test
    void likelierTheFurtherShort() {
        ReachRules.Reach one = ReachRules.assess(10, 9, CFG);
        ReachRules.Reach five = ReachRules.assess(10, 5, CFG);
        assertEquals(0.06, one.botchChance(), 1e-9);
        assertEquals(0.30, five.botchChance(), 1e-9);
        assertTrue(five.reaching());
        assertTrue(five.botches(0.29));
        assertFalse(five.botches(0.30));
    }

    @Test
    void neverAWall() {
        ReachRules.Reach far = ReachRules.assess(75, 1, CFG);
        assertEquals(74, far.gap());
        assertEquals(0.6, far.botchChance(), 1e-9);
        assertFalse(far.botches(0.6), "a novice still lands two crafts in five");
        assertEquals(2.5, far.costFactor(), 1e-9);
    }

    @Test
    void configIsClamped() {
        ReachRules.Config wild = new ReachRules.Config(-1, 3);
        assertEquals(0, wild.botchPerLevel());
        assertEquals(1, wild.maxBotch());
        assertSame(ReachRules.Reach.FINE.getClass(), ReachRules.assess(5, 1, wild).getClass());
        assertEquals(0, ReachRules.assess(5, 1, wild).botchChance());
    }
}
