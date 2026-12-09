package com.cybersicilian.exile.rules.lockpick;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LockRulesTest {
    @Test
    void betterLocksAreHarder() {
        var iron = LockRules.difficulty(LockTier.IRON, 0, 0);
        var brass = LockRules.difficulty(LockTier.BRASS, 0, 0);
        var steel = LockRules.difficulty(LockTier.STEEL, 0, 0);
        assertTrue(iron.pins() < brass.pins());
        assertEquals(0, iron.overset());
        assertTrue(steel.overset() > brass.overset());
        assertTrue(LockTier.STEEL.spools > 0 && LockTier.BRASS.spools == 0);
        assertTrue(LockTier.STEEL.wear > LockTier.IRON.wear);
    }

    @Test
    void skillGivesTensionAndALighterTouch() {
        var novice = LockRules.difficulty(LockTier.BRASS, 0, 0);
        var master = LockRules.difficulty(LockTier.BRASS, 0.6, 0.8);
        assertEquals(18, novice.tension());
        assertEquals(29, master.tension());
        assertEquals(0.2 * 0.2, master.overset(), 1e-9);
    }

    @Test
    void bonusesOutOfRangeAreClamped() {
        var d = LockRules.difficulty(LockTier.STEEL, -1, 5);
        assertEquals(LockTier.STEEL.tension, d.tension());
        assertEquals(0, d.overset());
        assertEquals(LockTier.IRON.tension, LockRules.difficulty(LockTier.IRON, Double.NaN, Double.NaN).tension());
    }

    @Test
    void townLocksShutOnlyAtNight() {
        assertFalse(LockRules.shut(true, 6000));
        assertTrue(LockRules.shut(true, 18000));
        assertTrue(LockRules.shut(true, 24000 * 3 + 13000));
        assertFalse(LockRules.shut(true, 23000));
        assertTrue(LockRules.shut(false, 6000), "an owner's own lock is always shut");
    }

    @Test
    void accessReadsKeyThenPickThenTheHour() {
        assertEquals(LockRules.Access.YOURS, LockRules.access(true, false, true, false, 18000));
        assertEquals(LockRules.Access.PICKED, LockRules.access(false, true, false, true, 18000));
        assertEquals(LockRules.Access.OPEN, LockRules.access(false, true, false, false, 6000));
        assertEquals(LockRules.Access.SHUT, LockRules.access(false, true, false, false, 18000));
        assertEquals(LockRules.Access.SHUT, LockRules.access(false, false, false, false, 6000));
        assertEquals(LockRules.Access.BARRED, LockRules.access(true, false, false, false, 6000));
        assertTrue(LockRules.Access.SHUT.keepsOut() && LockRules.Access.BARRED.keepsOut());
        assertFalse(LockRules.Access.OPEN.keepsOut() || LockRules.Access.PICKED.keepsOut() || LockRules.Access.YOURS.keepsOut());
    }

    @Test
    void aDeftWrenchAddsLifts() {
        assertEquals(LockTier.IRON.tension + 3, LockRules.difficulty(LockTier.IRON, 0, 0, 3).tension());
    }

    @Test
    void carefulHandsWearHalfAsFast() {
        assertEquals(2, LockRules.wear(LockTier.STEEL, PickSession.Feel.SLIP, false, 0));
        assertEquals(1, LockRules.wear(LockTier.STEEL, PickSession.Feel.SLIP, true, 0.9));
        assertEquals(1, LockRules.wear(LockTier.IRON, PickSession.Feel.OVERSET, true, 0.1));
        assertEquals(0, LockRules.wear(LockTier.IRON, PickSession.Feel.OVERSET, true, 0.9));
        assertEquals(0, LockRules.wear(LockTier.STEEL, PickSession.Feel.CLICK, true, 0.1));
    }

    @Test
    void dawnIsTheNextTwentyThreeThousand() {
        assertEquals(1000 + 5000, LockRules.nextDawn(1000, 18000));
        assertEquals(1000, LockRules.nextDawn(1000, 23000), "at dawn it is dawn");
        assertEquals(1000 + 23000, LockRules.nextDawn(1000, 24000 * 2));
    }

    @Test
    void tiersReadByTheirIds() {
        assertEquals(LockTier.BRASS, LockTier.byId("brass").orElseThrow());
        assertTrue(LockTier.byId("gold").isEmpty());
    }
}
