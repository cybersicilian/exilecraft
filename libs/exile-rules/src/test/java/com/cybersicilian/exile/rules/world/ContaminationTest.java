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
}
