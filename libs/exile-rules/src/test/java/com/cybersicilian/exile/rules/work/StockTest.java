package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StockTest {
    @Test
    void noRungBeatsTheMachineRecipe() {
        assertEquals(1, Stock.BEATING.yield(1), "the press gives one sheet an ingot; so does the hammer");
        assertEquals(2, Stock.DRAWING.yield(2), "the rolling mill gives two rods an ingot; so does the draw plate");
        assertEquals(2, Stock.CRANK_BENCH.yield(2));
        assertEquals(0, Stock.FILING.yield(0), "nothing from nothing");
    }

    @Test
    void theHandRungsTakeOneAndTheBenchAStack() {
        assertEquals(1, Stock.BEATING.batch());
        assertEquals(1, Stock.DRAWING.batch());
        assertEquals(1, Stock.FILING.batch());
        assertEquals(64, Stock.CRANK_BENCH.batch());
    }

    @Test
    void theCrankIsQuickerThanTheHand() {
        assertTrue(Stock.CRANK_BENCH.strokes() < Stock.DRAWING.strokes());
        assertTrue(Stock.CRANK_BENCH.strokes() < Stock.BEATING.strokes());
        assertEquals(1.0, Stock.FILING.progress(Stock.FILING.strokes()));
    }

    @Test
    void aRodFilesIntoScrews() {
        assertTrue(Stock.SCREWS_PER_ROD > 1);
    }
}
