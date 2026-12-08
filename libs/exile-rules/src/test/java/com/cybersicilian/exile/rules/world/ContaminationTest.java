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

    @Test
    void grazingBuildsABodyLoadThatClearsOffTheLand() {
        double land = Contamination.foodLoad(20);   // 1.0 an item
        assertEquals(0.5, Contamination.grazed(0, 0, Contamination.GRAZE_HALF_DAYS, 20), 1e-9, "halfway in half a day");
        assertEquals(0.75, Contamination.grazed(0, 0, 1, 20), 1e-9);
        assertTrue(Contamination.grazed(0, 0, 1000, 20) <= land, "never past the land's own load");
        assertEquals(land, Contamination.grazed(0, 0, 1000, 20), 1e-9);
        assertEquals(0, Contamination.grazed(0, 0, 10, 0.5), "under the line, nothing builds");
        assertEquals(0.5, Contamination.cleared(1, Contamination.CLEAR_HALF_DAYS), 1e-9, "off the land it halves");
        assertEquals(0, Contamination.cleared(0.011, 100), "cleared to clean under the floor");
        assertEquals(0.5, Contamination.grazed(1, Contamination.CLEAR_HALF_DAYS, 0, 20), 1e-9, "time away clears first");
        assertEquals(0.75, Contamination.grazed(0.5, 0, Contamination.GRAZE_HALF_DAYS, 20), 1e-9, "then it builds again");
        assertEquals(Contamination.foodLoad(5), Contamination.grazed(1, 0, 1000, 5), 1e-9, "a hotter animal on cooler land clears toward it");
        assertEquals(1, Contamination.grazed(1, 0, 0.01, 5), 0.01, "but slowly");
    }

    @Test
    void cleanFeedClearsFasterAndNewbornsInheritHalf() {
        double fourDays = Contamination.CLEAR_HALF_DAYS;
        assertEquals(Contamination.cleared(1, 1), Contamination.fed(1, 1, 0), 1e-9, "a day's clean feed is a day's clearing");
        assertEquals(Contamination.cleared(1, 1), Contamination.fed(1, 30, 0), 1e-9, "capped at one day however long since");
        assertEquals(Contamination.cleared(1, 0.1), Contamination.fed(1, 0.1, 0), 1e-9, "feeding again soon adds little");
        double daily = 1;
        for (int day = 0; day < fourDays; day++) daily = Contamination.fed(Contamination.cleared(daily, 1), 1, 0);
        assertEquals(0.25, daily, 1e-9, "fed clean daily, four days halve it twice");
        assertEquals(0.6, Contamination.fed(0.2, 1, 0.6), 1e-9, "hot fodder brings the body up to its load");
        assertEquals(0.8, Contamination.fed(0.8, 1, 0.6), 1e-9, "and clears nothing");
        assertEquals(0.25, Contamination.inherited(1, 0), 1e-9, "half the parents' average");
        assertEquals(0.5, Contamination.inherited(1, 1), 1e-9);
        assertEquals(0, Contamination.inherited(0.01, 0.01), "clean under the floor");
    }

    @Test
    void poolsKeepTheirLoadAndAnimalsReadAsLand() {
        assertEquals(0.4, Contamination.pooled(1.6, 4), 1e-9);
        assertEquals(0, Contamination.pooled(0.02, 64), "rounded under the floor: clean");
        assertTrue(Contamination.poolKeeps(0, 64), "a clean pool keeps");
        assertTrue(Contamination.poolKeeps(0.04, 4), "0.01 each still carries");
        assertTrue(!Contamination.poolKeeps(0.02, 64), "one hot item into many clean would vanish: refused");
        assertEquals(10, Contamination.bodyUnits(Contamination.foodLoad(10)), 1e-9, "a cow grazed full reads its land");
        assertEquals(0, Contamination.bodyUnits(0));
    }

    @Test
    void stationBatchesKeepAHotInputAtTheFloor() {
        assertEquals(0.4, Contamination.batchShare(1.6, 4), 1e-9, "an even share as pooled");
        assertEquals(Contamination.FLOOR, Contamination.batchShare(0.02, 64), 1e-9, "one hot item baked onto 63 clean");
        assertEquals(0, Contamination.batchShare(0, 64), "a clean batch stays clean");
        assertEquals(0, Contamination.batchShare(0.004, 64), "under the floor in all: no hot input");
        assertEquals(0, Contamination.batchShare(1, 0), "no items");
    }
}
