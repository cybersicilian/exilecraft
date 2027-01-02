package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.FishingRules.Water;
import java.util.List;
import org.junit.jupiter.api.Test;

class FishingRulesTest {

    @Test
    void overnightHaulSurvivesSleepWithoutReplayingMissedNights() {
        assertEquals(-1, FishingRules.dueNight(21999,14000,-1));
        assertEquals(0, FishingRules.dueNight(22000,14000,-1));
        assertEquals(0, FishingRules.dueNight(24000,14000,-1));
        assertEquals(-1, FishingRules.dueNight(24000,24000,-1));
        assertEquals(-1, FishingRules.dueNight(24001,14000,0));
        assertEquals(-1, FishingRules.dueNight(30000,14000,-1));
        assertEquals(2, FishingRules.dueNight(72000,1000,-1));
        assertEquals(-1, FishingRules.dueNight(72001,1000,2));
    }

    @Test
    void aFishTaggedWithSeveralWatersCountsAsTheHardest() {
        assertEquals(Water.RIVER, FishingRules.hardest(List.of()));
        assertEquals(Water.NIGHT_STORM, FishingRules.hardest(List.of(Water.SEA, Water.NIGHT_STORM)));
        assertEquals(Water.LEGENDARY, FishingRules.hardest(List.of(Water.LEGENDARY, Water.LAVA)));
    }

    @Test
    void harderWatersPayMore() {
        Water[] all = Water.values();
        for (int i = 1; i < all.length; i++) assertTrue(all[i].xp() > all[i - 1].xp(), all[i].name());
        assertTrue(FishingRules.CRATE_XP > FishingRules.OTHER_XP);
    }

    @Test
    void aCatchPaysByWhatItIs() {
        assertEquals(Water.SEA.xp(), FishingRules.xp(FishingRules.Catch.FISH, Water.SEA));
        assertEquals(FishingRules.CRATE_XP, FishingRules.xp(FishingRules.Catch.CRATE, Water.LEGENDARY));
        assertEquals(FishingRules.OTHER_XP, FishingRules.xp(FishingRules.Catch.OTHER, Water.RIVER));
        assertTrue(FishingRules.isSpecies(FishingRules.Catch.FISH));
        assertFalse(FishingRules.isSpecies(FishingRules.Catch.CRATE));
    }

    @Test
    void powerBecomesLuckOnTheHook() {
        assertEquals(0, FishingRules.luck(0));
        assertEquals(0, FishingRules.luck(9.9));
        assertEquals(1, FishingRules.luck(10));
        assertEquals(3, FishingRules.luck(30), "Fishing 99's power is Luck of the Sea III");
        assertEquals(0, FishingRules.luck(-5));
    }

    @Test
    void biteSpeedBecomesLure() {
        assertEquals(0, FishingRules.lure(0));
        assertEquals(0, FishingRules.lure(0.1));
        assertEquals(1, FishingRules.lure(0.3), "Fishing 99's faster bites are one level of lure");
        assertEquals(0, FishingRules.lure(-1));
    }

    @Test
    void watchingTheFloatAlwaysProtectsAMovingLine() {
        for (int level = 1; level <= 99; level++) {
            double dot = Technique.facing(level, 20, 50);
            assertFalse(FishingRules.lineSnaps(true, .2, 1.0 >= dot));
            assertTrue(FishingRules.lineSnaps(true, .2, 0.0 >= dot));
        }
    }

    @Test
    void onlyAnUndersizedFishGoesBack() {
        assertTrue(FishingRules.undersized(20, 24));
        assertFalse(FishingRules.undersized(24, 24), "a fish at the legal length is a keeper");
        assertFalse(FishingRules.undersized(0, 24), "no length read: not undersized");
        assertFalse(FishingRules.undersized(20, 0), "no legal length known: not undersized");
    }

    @Test
    void aLineFromABoatUnderWaySnapsUnlessBraced() {
        assertTrue(FishingRules.lineSnaps(true, 0.3, false));
        assertFalse(FishingRules.lineSnaps(true, 0.3, true), "Sea Legs fishes from a moving boat");
        assertFalse(FishingRules.lineSnaps(true, 0.01, false), "a boat at rest is a fine place to fish");
        assertFalse(FishingRules.lineSnaps(false, 0.3, false), "only a boat");
    }

    @Test
    void trapsThinAChunksStockAndItComesBackSlowly() {
        assertEquals(FishingRules.TRAP_STOCK, FishingRules.trapStock(FishingRules.TRAP_STOCK, 0));
        assertEquals(0, FishingRules.trapStock(0, FishingRules.TRAP_REFILL_TICKS - 1), "nothing back before a refill");
        assertEquals(1, FishingRules.trapStock(0, FishingRules.TRAP_REFILL_TICKS));
        assertEquals(FishingRules.TRAP_STOCK, FishingRules.trapStock(2, 1_000_000), "never above the stock");
        assertEquals(3, FishingRules.trapStock(3, -50), "time running back adds nothing");
    }

    @Test
    void aNightLineRollsInTheHourBeforeSunrise() {
        assertTrue(FishingRules.nightLineHour(22_500));
        assertTrue(FishingRules.nightLineHour(5 * 24_000L + 22_000), "any day");
        assertFalse(FishingRules.nightLineHour(23_000), "sunrise is too late");
        assertFalse(FishingRules.nightLineHour(18_000), "midnight is too early");
        assertFalse(FishingRules.nightLineHour(6_000), "never by day");
    }
}
