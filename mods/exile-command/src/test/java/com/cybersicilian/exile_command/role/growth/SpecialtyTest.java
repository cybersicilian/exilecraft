package com.cybersicilian.exile_command.role.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A town's specialty read from its ground (Ian 2026-12-11, more variety): the land decides what it grows into. */
class SpecialtyTest {
    @Test
    void aLakeTownFishes() {
        assertEquals("fishing", Specialty.choose(30, 10, 5, 0, 30, 100, 4));
    }

    @Test
    void steepOrRockyGroundQuarries() {
        assertEquals("quarry", Specialty.choose(0, 10, 30, 0, 30, 100, 4));
        assertEquals("quarry", Specialty.choose(0, 10, 5, 0, 60, 100, 30));
    }

    @Test
    void sandBlowsGlassAndWoodsCutTimber() {
        assertEquals("sand", Specialty.choose(0, 0, 0, 40, 10, 100, 2));
        assertEquals("timber", Specialty.choose(0, 40, 0, 0, 30, 100, 6));
    }

    @Test
    void flatGrassFarmsAndAnythingElseTrades() {
        assertEquals("farming", Specialty.choose(0, 10, 5, 0, 60, 100, 4));
        assertEquals("market", Specialty.choose(10, 20, 10, 10, 40, 100, 12));
    }

    @Test
    void everySpecialtyNamesTradesTheBlueprintsHave() {
        for (String s : Specialty.all()) assertTrue(!Specialty.TRADES.get(s).isEmpty(), s);
    }
}
