package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FireRulesTest {
    @Test
    void energyIsBurnTimeTimesTheFactor() {
        assertEquals(300, FireRules.energy(300, 1.0));
        assertEquals(150, FireRules.energy(300, 0.5));
        assertEquals(0, FireRules.energy(0, 1.0));
        assertEquals(0, FireRules.energy(-5, 1.0));
    }

    @Test
    void theOldRecipeStillFillsADefaultKiln() {
        int sticksAndLogs = 4 * 100 + 4 * 300;
        assertEquals(FireRules.KILN_DEFAULT_ENERGY, sticksAndLogs);
        assertTrue(FireRules.kilnReady(sticksAndLogs, FireRules.KILN_DEFAULT_ENERGY, 1, FireRules.KILN_MIN_KINDLING));
        assertTrue(FireRules.kilnReady(1600, FireRules.KILN_DEFAULT_ENERGY, 1, 1), "one charcoal does it too");
    }

    @Test
    void kindlingIsNeededToCatch() {
        assertFalse(FireRules.kilnReady(5000, 1600, 0, 1));
        assertEquals(2, FireRules.kilnStage(5000, 1600, 0, 1));
        assertFalse(FireRules.kilnReady(5000, 1600, 0, 0), "never fewer than one piece");
    }

    @Test
    void kilnStagesFollowTheFraction() {
        assertEquals(0, FireRules.kilnStage(0, 1600, 0, 1));
        assertEquals(1, FireRules.kilnStage(50, 1600, 1, 1));
        assertEquals(1, FireRules.kilnStage(799, 1600, 1, 1));
        assertEquals(2, FireRules.kilnStage(800, 1600, 1, 1));
        assertEquals(3, FireRules.kilnStage(1600, 1600, 1, 1));
    }

    @Test
    void percentRoundsDownAndClamps() {
        assertEquals(60, FireRules.percent(960, 1600));
        assertEquals(100, FireRules.percent(4000, 1600));
        assertEquals(0, FireRules.percent(0, 1600));
    }

    @Test
    void storesClampAtTheCap() {
        assertTrue(FireRules.accepts(1500, 300, 1600));
        assertEquals(1600, FireRules.add(1500, 300, 1600));
        assertFalse(FireRules.accepts(1600, 300, 1600));
        assertFalse(FireRules.accepts(0, 0, 1600));
    }

    @Test
    void aFreshLightBurnsAboutTwoMinutes() {
        assertEquals(120, FireRules.secondsLeft(FireRules.CAMPFIRE_LIGHT_ENERGY, FireRules.CAMPFIRE_TICKS_PER_UNIT));
        assertEquals(75, FireRules.secondsLeft(300, FireRules.CAMPFIRE_TICKS_PER_UNIT), "a log");
    }

    @Test
    void campfireBands() {
        assertEquals(0, FireRules.campfireBand(0));
        assertEquals(0, FireRules.campfireBand(100));
        assertEquals(1, FireRules.campfireBand(FireRules.CAMPFIRE_LIGHT_ENERGY), "a fresh light burns low");
        assertEquals(2, FireRules.campfireBand(1200));
        assertEquals(3, FireRules.campfireBand(FireRules.CAMPFIRE_MAX_ENERGY));
    }

    @Test
    void campfireStages() {
        assertEquals(FireRules.STAGE_ROARING, FireRules.litStage(FireRules.CAMPFIRE_LIGHT_ENERGY), "a fresh light roars");
        assertEquals(FireRules.STAGE_ROARING, FireRules.litStage(FireRules.CAMPFIRE_MAX_ENERGY));
        assertEquals(FireRules.STAGE_STEADY, FireRules.litStage(300), "75 s left");
        assertEquals(FireRules.STAGE_LOW, FireRules.litStage(160), "40 s left");
        assertEquals(FireRules.STAGE_DYING, FireRules.litStage(40));
        assertEquals(FireRules.STAGE_DYING, FireRules.litStage(0));
    }

    @Test
    void unlitStagesFollowHowItWentOut() {
        assertEquals(FireRules.STAGE_OUT, FireRules.unlitStage(FireRules.STAGE_STEADY, false), "a shovel");
        assertEquals(FireRules.STAGE_DOUSED, FireRules.unlitStage(FireRules.STAGE_ROARING, true), "water");
        assertEquals(FireRules.STAGE_DOUSED, FireRules.unlitStage(FireRules.STAGE_DOUSED, false), "stays wet");
        assertEquals(FireRules.STAGE_LAID, FireRules.unlitStage(FireRules.STAGE_LAID, true));
        assertEquals(FireRules.STAGE_OUT, FireRules.unlitStage(FireRules.STAGE_OUT, false));
    }

    @Test
    void stageLight() {
        assertEquals(15, FireRules.stageLight(FireRules.STAGE_ROARING));
        assertEquals(13, FireRules.stageLight(FireRules.STAGE_STEADY));
        assertEquals(10, FireRules.stageLight(FireRules.STAGE_LOW));
        assertEquals(6, FireRules.stageLight(FireRules.STAGE_DYING));
        assertEquals(0, FireRules.stageLight(FireRules.STAGE_OUT));
        assertEquals(0, FireRules.stageLight(FireRules.STAGE_DOUSED));
        assertEquals(0, FireRules.stageLight(FireRules.STAGE_LAID));
    }

    @Test
    void kilnLoadWantsTheWholeDeficitInOneHaul() {
        assertEquals(3, FireRules.kilnLoad(0, 1000, 0, 2, 400));     // 1000 short, 400 a piece: three pieces
        assertEquals(1, FireRules.kilnLoad(900, 1000, 0, 2, 400));   // a little short: one
        assertEquals(2, FireRules.kilnLoad(1000, 1000, 0, 2, 400));  // energy met: the kindling it lacks
        assertEquals(1, FireRules.kilnLoad(1000, 1000, 2, 2, 400));  // never less than one
        assertEquals(1, FireRules.kilnLoad(0, 1000, 0, 2, 0));       // a fuel of unknown worth: one
    }
}
