package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StoneTest {
    @Test
    void aRungNeverBeatsTheCuttingRecipe() {
        assertEquals(2, Stone.CRANK_STONE_SAW.yield(2), "two slabs a block, as the stonecutter gives");
        assertEquals(1, Stone.MASON_TABLE.yield(1));
    }

    @Test
    void theTableTakesOneTheSawAStack() {
        assertEquals(1, Stone.MASON_TABLE.batch());
        assertEquals(64, Stone.CRANK_STONE_SAW.batch());
        assertEquals(6, Stone.MASON_TABLE.strokes());
    }

    @Test
    void feedStopsAtTheBrim() {
        assertEquals(8, Stone.feed(0, Stone.GRIT_CUTS, Stone.GRIT_MAX));
        assertEquals(60, Stone.feed(60, Stone.GRIT_CUTS, Stone.GRIT_MAX), "no room for another sand");
        assertEquals(64, Stone.feed(48, Stone.WATER_CUTS, Stone.WATER_MAX));
    }

    @Test
    void everyEighthCutLeavesGravel() {
        assertEquals(0, Stone.offcuts(0));
        assertEquals(0, Stone.offcuts(7));
        assertEquals(1, Stone.offcuts(8));
        assertEquals(1, Stone.offcuts(16));
    }
}
