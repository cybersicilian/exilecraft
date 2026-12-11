package com.cybersicilian.exile.rules.pickpocket;

import static com.cybersicilian.exile.rules.pickpocket.PickpocketRules.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.pickpocket.PickpocketRules.Mark;
import java.util.List;
import org.junit.jupiter.api.Test;

class PickpocketRulesTest {
    @Test
    void playersAreNeverMarks() {
        for (int level : new int[] {0, 50, 99}) {
            assertTrue(refusal(Mark.PLAYER, level, true).isPresent());
            assertTrue(refusal(Mark.OTHER, level, true).isPresent());
        }
    }

    @Test
    void townsfolkOpenToAnyoneHostilesNeedPocketAMobBossesMasterThief() {
        assertTrue(refusal(Mark.TOWNSFOLK, 0, false).isEmpty());
        assertTrue(refusal(Mark.HOSTILE, 99, false).isPresent());
        assertTrue(refusal(Mark.HOSTILE, 50, true).isEmpty());
        assertTrue(refusal(Mark.BOSS, 98, true).isPresent());
        assertTrue(refusal(Mark.BOSS, 99, false).isEmpty());
    }

    @Test
    void behindIsTheMarksBackSixtyDegreesEachWay() {
        // yaw 0 faces +z: the back is -z
        assertTrue(behind(0, 0, -2));
        assertTrue(behind(0, 1, -2));
        assertFalse(behind(0, 0, 2));
        assertFalse(behind(0, 2, 0));
        // yaw 90 faces -x: the back is +x
        assertTrue(behind(90, 2, 0));
        assertFalse(behind(90, -2, 0));
    }

    @Test
    void onceInAPocketAHalfTurnDoesNotEndIt() {
        // yaw 0 faces +z. Back over the mark's shoulder is too far round to open a pocket, but a thief already in it stays.
        assertFalse(behind(0, 2, -1));
        assertTrue(stillBehind(0, 2, -1));
        assertTrue(stillBehind(0, 0, -2));
        // square to its side or ahead is in its view: not
        assertFalse(stillBehind(0, 2, 0));
        assertFalse(stillBehind(0, 0, 2));
    }

    @Test
    void bumpAndBossesNeedNoBack() {
        assertTrue(needsBehind(Mark.TOWNSFOLK, false));
        assertFalse(needsBehind(Mark.TOWNSFOLK, true));
        assertFalse(needsBehind(Mark.BOSS, false));
    }

    @Test
    void liftsQuickenWithLevelAndBumpHalvesThem() {
        assertEquals(SLOWEST, liftTicks(0, false));
        assertEquals(FASTEST, liftTicks(99, false));
        assertTrue(liftTicks(50, false) < SLOWEST && liftTicks(50, false) > FASTEST);
        assertEquals(liftTicks(0, false) / 2, liftTicks(0, true));
        assertEquals(SLOWEST, liftTicks(-5, false));
    }

    @Test
    void plainlySeenNovicesAreUsuallyCaughtMastersSeldom() {
        assertEquals(0.65, catchChance(1, 0), 1e-9);
        assertEquals(0.20, catchChance(1, 99), 1e-9);
        assertEquals(0.05, catchChance(0, 0), 1e-9);
        assertTrue(catchChance(0.5, 30) < catchChance(0.5, 10));
        assertTrue(caught(1, 0, 0.6));
        assertFalse(caught(1, 0, 0.7));
        assertTrue(catchChance(0, 99) >= FLOOR);
    }

    @Test
    void aCleanLiftMustSlipPastTheMarkAndEveryoneWhoSees() {
        assertEquals(0.95, cleanChance(0, List.of(), 0), 1e-9);
        assertEquals(0.35, cleanChance(1, List.of(), 0), 1e-9);
        assertEquals(0.95 * 0.35, cleanChance(0, List.of(1.0), 0), 1e-9);
        assertEquals(0.80 * 0.80 * 0.80, cleanChance(1, List.of(1.0, 1.0), 99), 1e-9);
        assertTrue(cleanChance(0.5, List.of(0.5), 60) > cleanChance(0.5, List.of(0.5), 10));
    }

    @Test
    void grudgesSoftenWithTheBonusButNeverVanish() {
        assertEquals(1, grudgeWeight(0), 1e-9);
        assertEquals(0.5, grudgeWeight(0.5), 1e-9);
        assertEquals(-25, grudgeDelta(-25, 1));
        assertEquals(-13, grudgeDelta(-25, 0.5));
        assertEquals(-1, grudgeDelta(-1, 0.1));
        assertEquals(0, grudgeDelta(-25, 0));
    }

    @Test
    void dailyThingsComeBackAfterADay() {
        assertTrue(innocentReady(-1, 0));
        assertFalse(innocentReady(100, 100 + DAY - 1));
        assertTrue(innocentReady(100, 100 + DAY));
        assertTrue(refill(-1, 5));
        assertFalse(refill(0, DAY - 1));
    }

    @Test
    void shadowTakesTenSecondsOfFollowingAtADistance() {
        assertFalse(shadowed(0, SHADOW_FOLLOW - 1));
        assertTrue(shadowed(0, SHADOW_FOLLOW));
        assertFalse(following(2));
        assertTrue(following(8));
        assertFalse(following(20));
    }

    @Test
    void unlocksAtTheirLevels() {
        assertFalse(seesContents(19));
        assertTrue(seesContents(20));
        assertFalse(canPlant(44));
        assertTrue(canPlant(45));
        assertFalse(canPlantBomb(Mark.TOWNSFOLK, true));
        assertFalse(canPlantBomb(Mark.HOSTILE, false));
        assertTrue(canPlantBomb(Mark.HOSTILE, true));
    }
}
