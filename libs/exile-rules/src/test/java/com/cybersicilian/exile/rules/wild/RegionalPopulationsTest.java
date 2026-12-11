package com.cybersicilian.exile.rules.wild;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.wild.RegionalPopulations.Abundance;
import org.junit.jupiter.api.Test;

class RegionalPopulationsTest {
    private static final double CAP = RegionalPopulations.DEFAULT_CAPACITY;
    private static final RoomClimate.Outdoor MILD_WET = new RoomClimate.Outdoor(18.0, 0.8);
    private static final RoomClimate.Outdoor MILD_DRY = new RoomClimate.Outdoor(18.0, 0.15);
    private static final RoomClimate.Outdoor COLD_WET = new RoomClimate.Outdoor(2.0, 0.8);
    private static final RoomClimate.Outdoor FREEZING_DRY = new RoomClimate.Outdoor(-8.0, 0.15);
    private static final RoomClimate.Outdoor HOT_DRY = new RoomClimate.Outdoor(36.0, 0.10);

    @Test
    void killsThinSpawnWeightAndHuntedOutStopsSpawns() {
        double full = CAP;
        assertEquals(1.0, RegionalPopulations.spawnWeight(full, CAP), 1e-9);
        assertEquals(Abundance.PLENTY, Abundance.of(full, CAP));

        double thinned = RegionalPopulations.afterKills(full, 6);
        assertEquals(10.0, thinned, 1e-9);
        assertTrue(RegionalPopulations.spawnWeight(thinned, CAP) < 1.0);
        assertTrue(RegionalPopulations.spawnWeight(thinned, CAP) > 0.0);
        assertEquals(Abundance.THINNING, Abundance.of(thinned, CAP));

        double scarce = RegionalPopulations.afterKills(thinned, 7);
        assertEquals(3.0, scarce, 1e-9);
        assertEquals(Abundance.SCARCE, Abundance.of(scarce, CAP));

        double gone = RegionalPopulations.afterKills(scarce, 5);
        assertEquals(0.0, gone, 1e-9);
        assertEquals(0.0, RegionalPopulations.spawnWeight(gone, CAP), 1e-9);
        assertEquals(Abundance.GONE, Abundance.of(gone, CAP));
        assertFalse(RegionalPopulations.allowsSpawn(gone, CAP, 0.0));
    }

    @Test
    void regrowthIsFasterInMildWetRegionsThanColdOrDryOnes() {
        double mildWet = RegionalPopulations.dailyRegrowth(MILD_WET);
        double mildDry = RegionalPopulations.dailyRegrowth(MILD_DRY);
        double coldWet = RegionalPopulations.dailyRegrowth(COLD_WET);
        double freezingDry = RegionalPopulations.dailyRegrowth(FREEZING_DRY);
        double hotDry = RegionalPopulations.dailyRegrowth(HOT_DRY);

        assertTrue(mildWet > mildDry, "mild/wet should regrow faster than mild/dry");
        assertTrue(mildWet > coldWet, "mild/wet should regrow faster than cold/wet");
        assertTrue(mildWet > hotDry, "mild/wet should regrow faster than hot/dry");
        assertTrue(coldWet > freezingDry, "cold/wet should regrow faster than freezing/dry");

        double afterMildWet = RegionalPopulations.regrow(4.0, CAP, MILD_WET, 5);
        double afterMildDry = RegionalPopulations.regrow(4.0, CAP, MILD_DRY, 5);
        double afterColdWet = RegionalPopulations.regrow(4.0, CAP, COLD_WET, 5);
        assertTrue(afterMildWet > afterMildDry);
        assertTrue(afterMildWet > afterColdWet);
    }

    @Test
    void huntedOutSpeciesRecolonizesSlowlyThenResumesSpawning() {
        double day1 = RegionalPopulations.regrow(0.0, CAP, MILD_WET, 1);
        assertTrue(day1 > 0.0 && day1 < 1.0);
        assertEquals(Abundance.GONE, Abundance.of(day1, CAP));
        assertEquals(0.0, RegionalPopulations.spawnWeight(day1, CAP), 1e-9);

        double day2 = RegionalPopulations.regrow(0.0, CAP, MILD_WET, 2);
        assertTrue(day2 >= 1.0);
        assertEquals(Abundance.SCARCE, Abundance.of(day2, CAP));
        assertTrue(RegionalPopulations.spawnWeight(day2, CAP) > 0.0);

        // Freezing dry takes much longer to recolonize from 0.
        double coldDay2 = RegionalPopulations.regrow(0.0, CAP, FREEZING_DRY, 2);
        assertTrue(coldDay2 < 1.0);
        assertEquals(Abundance.GONE, Abundance.of(coldDay2, CAP));

        // Clamps at capacity over many days.
        assertEquals(CAP, RegionalPopulations.regrow(0.0, CAP, MILD_WET, 500), 1e-9);
    }

    @Test
    void abundanceIdsMatchExpectedWords() {
        assertEquals("plenty", Abundance.PLENTY.id());
        assertEquals("thinning", Abundance.THINNING.id());
        assertEquals("scarce", Abundance.SCARCE.id());
        assertEquals("gone", Abundance.GONE.id());
    }
}
