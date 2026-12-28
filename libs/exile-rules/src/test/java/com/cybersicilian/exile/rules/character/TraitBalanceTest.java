package com.cybersicilian.exile.rules.character;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TraitBalanceTest {
    @Test void opposingTraitsCancelAtEveryStartingStanding() {
        assertEquals(0, TraitBalance.townStanding(0, false, false));
        assertEquals(20, TraitBalance.townStanding(0, true, false));
        assertEquals(-20, TraitBalance.townStanding(0, false, true));
        for (int base = -100; base <= 100; base++) {
            assertEquals(base, TraitBalance.townStanding(base, true, true));
        }
    }

    @Test void silverAloneStillRespectsKinPenalties() {
        for (int base : new int[]{-20, -30, -50, -60}) {
            int silver = TraitBalance.townStanding(base, true, false);
            assertTrue(silver > base && silver < 0);
            assertEquals(base - 20, TraitBalance.townStanding(base, false, true));
        }
    }

    @Test void drinkingWardedMagicHasDiminishingReturns() {
        assertEquals(0.5, TraitBalance.wardScale(0.5, false));
        assertEquals(0.375, TraitBalance.wardScale(0.5, true) / 2);
        assertEquals(1, TraitBalance.wardScale(1, true));
        assertEquals(0, TraitBalance.wardScale(0, true));
    }

    @Test void noiseAlwaysCostsAndStillnessDoesNotMultiplyConcealment() {
        for (boolean kobold : new boolean[]{true, false}) {
            assertTrue(TraitBalance.visibility(kobold, true, false) >= 1.25);
            assertTrue(TraitBalance.visibility(kobold, false, false) < TraitBalance.visibility(kobold, true, false));
            assertEquals(0.5, TraitBalance.visibility(kobold, true, true));
            assertEquals(0.1, TraitBalance.visibility(kobold, false, true));
        }
        assertEquals(0.7, TraitBalance.visibility(true, false, false));
        assertEquals(1.5, TraitBalance.visibility(false, true, false));
    }

    @Test void ambushOnlyDoublesTheSwing() {
        assertEquals(0, TraitBalance.melee(0, true, true));
        assertEquals(4, TraitBalance.melee(1, false, true));
        assertEquals(5, TraitBalance.melee(1, true, true));
        assertEquals(14, TraitBalance.melee(7, true, false));
    }

    @Test void protectedLandingsCannotAttackAndTowerDropsAreCapped() {
        assertEquals(0, TraitBalance.landing(-2));
        assertEquals(0, TraitBalance.landing(0));
        assertEquals(6, TraitBalance.landing(4));
        assertEquals(12, TraitBalance.landing(250));
    }

    @Test void idleCannotBypassHungerOrHealWithoutKills() {
        assertEquals(1, TraitBalance.idlePulse(false, 0, false));
        assertEquals(0, TraitBalance.idlePulse(false, 0, true));
        assertEquals(0, TraitBalance.idlePulse(true, 0, false));
        float saved = TraitBalance.bank(0, 0.5f);
        assertEquals(0.25f, TraitBalance.idlePulse(true, saved, false));
        saved = TraitBalance.bank(saved, 6);
        assertEquals(3, saved);
        for (int i = 0; i < 100; i++) saved -= TraitBalance.idlePulse(true, saved, false);
        assertEquals(0, saved);
    }
}
