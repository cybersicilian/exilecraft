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
    void aBucketByPipeIsABucketByHand() {
        assertEquals(Stone.WATER_CUTS * Stone.CUT_PARTS, Stone.waterParts(Stone.BUCKET_MB), "a piped bucket is sixteen cuts");
        assertEquals(4000, Stone.roomMb(0), "the trough holds four buckets");
        assertEquals(0, Stone.roomMb(Stone.TROUGH_PARTS));
        assertEquals(1000, Stone.roomMb(Stone.TROUGH_PARTS - Stone.waterParts(1000)));
    }

    @Test
    void everyEighthCutLeavesGravel() {
        assertEquals(0, Stone.offcuts(0));
        assertEquals(0, Stone.offcuts(7));
        assertEquals(1, Stone.offcuts(8));
        assertEquals(1, Stone.offcuts(16));
    }
}
