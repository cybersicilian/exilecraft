package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.cybersicilian.exile.rules.FishingRules.Water;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class FishingRulesTest {
    private static final Set<String> NO_PERKS = Set.of();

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
    void riverFishBiteFromTheStart() {
        assertTrue(FishingRules.mayFish(Water.RIVER, 1, NO_PERKS::contains));
        assertFalse(FishingRules.mayFish(Water.SEA, 1, NO_PERKS::contains));
    }

    @Test
    void eachWaterOpensAtItsLevel() {
        for (Water w : List.of(Water.CAVE, Water.SKY, Water.SEA, Water.LAVA, Water.NIGHT_STORM, Water.LEGENDARY)) {
            assertFalse(FishingRules.mayFish(w, w.level() - 1, NO_PERKS::contains), w.name());
            assertTrue(FishingRules.mayFish(w, w.level(), NO_PERKS::contains), w.name());
        }
    }

    @Test
    void theVoidNeedsTheAbyssalNodeAsWellAsTheLevel() {
        assertFalse(FishingRules.mayFish(Water.VOID, 99, NO_PERKS::contains));
        assertTrue(FishingRules.mayFish(Water.VOID, 90, Set.of("fishing.abyssal")::contains));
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
    void mediumsMapToTheirWaters() {
        assertEquals(Water.LAVA, FishingRules.forMedium("lava"));
        assertEquals(Water.VOID, FishingRules.forMedium("void"));
        assertEquals(Water.RIVER, FishingRules.forMedium("water"));
    }

    /** The levels here are the Fishing table's unlock verbs (Rule 4); the table and the rules must not drift apart. */
    @Test
    void levelsMatchTheFishingTable() throws IOException {
        Path table = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/skills/fishing.json");
        assumeTrue(Files.exists(table), "fishing.json is read from the repository checkout");
        String json = Files.readString(table);
        String unlocks = json.substring(json.indexOf("\"unlocks\""), json.indexOf("\"branches\""));
        Matcher m = Pattern.compile("\"level\":\\s*(\\d+)").matcher(unlocks);
        Set<Integer> levels = new java.util.HashSet<>();
        while (m.find()) levels.add(Integer.parseInt(m.group(1)));
        for (Water w : Water.values()) {
            if (w.perk() != null) {
                assertTrue(json.contains("\"id\": \"" + w.perk().substring("fishing.".length()) + "\""), w.perk());
                assertTrue(json.contains("\"level\": " + w.level()), w.name());
            } else {
                assertTrue(levels.contains(w.level()), w.name() + " opens at " + w.level() + ", not an unlock level");
            }
        }
    }

    @Test
    void onlyAnUndersizedFishGoesBackAndOnlyFromFishing45() {
        assertTrue(FishingRules.undersized(20, 24));
        assertFalse(FishingRules.undersized(24, 24), "a fish at the legal length is a keeper");
        assertFalse(FishingRules.undersized(0, 24), "no length read: not undersized");
        assertFalse(FishingRules.undersized(20, 0), "no legal length known: not undersized");
        assertTrue(FishingRules.mayRelease(45, 20, 24));
        assertFalse(FishingRules.mayRelease(44, 20, 24), "below Fishing 45 nothing is released");
        assertFalse(FishingRules.mayRelease(99, 30, 24), "a legal fish is kept");
    }

    @Test
    void aLineFromABoatUnderWaySnapsWithoutSeaLegs() {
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
