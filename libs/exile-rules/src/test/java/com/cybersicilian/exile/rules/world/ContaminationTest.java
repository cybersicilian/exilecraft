package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.Contamination.Kind;
import org.junit.jupiter.api.Test;

class ContaminationTest {
    @Test
    void falloutHalvesEveryEightDaysAndSpillsEveryForty() {
        assertEquals(50, Contamination.decayed(100, 8, Kind.FALLOUT.halfLifeDays()), 1e-9);
        assertEquals(25, Contamination.decayed(100, 16, Kind.FALLOUT.halfLifeDays()), 1e-9);
        assertEquals(50, Contamination.decayed(100, 40, Kind.SPILL.halfLifeDays()), 1e-9);
        assertEquals(50, Contamination.decayedTicks(100, 8 * 24000L, Kind.FALLOUT), 1e-9);
        assertEquals(100, Contamination.decayed(100, 0, 8), "no time, no decay");
        assertEquals(0, Contamination.decayed(0, 8, 8));
    }

    @Test
    void scrapingEveryColumnTakesMostOfIt() {
        double left = Math.pow(1 - Contamination.scrapeShare(), Contamination.COLUMNS);
        assertEquals(1 - Contamination.SCRAPED_WHOLE, left, 1e-9);
    }

    @Test
    void twoDaysOfRainHalveIt() {
        assertEquals(0.5, Contamination.washFactor(2400), 1e-9);
        assertEquals(1, Contamination.washFactor(0));
    }

    @Test
    void bandsRiseWithTheLevelToACap() {
        assertEquals(0, Contamination.bands(0.9, 1));
        assertEquals(1, Contamination.bands(1, 1));
        assertEquals(10, Contamination.bands(10.5, 1));
        assertEquals(Contamination.MAX_BANDS, Contamination.bands(1e9, 1));
        assertEquals(0, Contamination.bands(10, 0), "no line, no bands");
    }

    @Test
    void unknownKindsReadAsLongLived() {
        assertEquals(Kind.FALLOUT, Kind.byId("fallout"));
        assertEquals(Kind.SPILL, Kind.byId("meltdown"));
    }

    @Test
    void foodFromHotLandCarriesAShareAndDosesWhenEaten() {
        assertEquals(0, Contamination.foodLoad(0.99), "under the line, clean");
        assertEquals(0.05, Contamination.foodLoad(1), 1e-9);
        assertEquals(1.0, Contamination.foodLoad(20), 1e-9);
        assertEquals(0.1, Contamination.eatenDose(1), 1e-9);
        assertEquals(0, Contamination.eatenDose(0));
        assertEquals(1, Contamination.eatenDose(Contamination.foodLoad(200)), 1e-9, "a hot field's food: one item sets it in");
    }

    @Test
    void livestockSlowAndStopBreedingAsItRises() {
        assertEquals(-1, Contamination.livestockSlowness(0.5));
        assertEquals(0, Contamination.livestockSlowness(1));
        assertEquals(1, Contamination.livestockSlowness(10));
        assertEquals(2, Contamination.livestockSlowness(5000));
        assertEquals(0, Contamination.barren(0.5));
        assertEquals(0.5, Contamination.barren(50), 1e-9);
        assertEquals(1, Contamination.barren(400), 1e-9);
    }
}
