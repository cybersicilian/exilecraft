package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GrainTest {
    @Test
    void theQuernTakesAStackAndAddsNothingToTheMillstonesYield() {
        assertEquals(64, Grain.QUERN.batch(), "a stack in the eye");
        assertEquals(1, Grain.QUERN.yield(1), "one flour where the millstone guarantees one");
        assertEquals(3, Grain.QUERN.yield(3));
        assertEquals(0, Grain.QUERN.byproducts());
    }

    @Test
    void twoTurnsAGrainFewerThanThePestlesSix() {
        assertEquals(2, Grain.QUERN.strokes());
        assertTrue(Grain.QUERN.strokes() < 6, "the crank is less work a grain than the pestle");
        assertEquals(0.5, Grain.QUERN.progress(1), 1e-9);
        assertEquals(1.0, Grain.QUERN.progress(2), 1e-9);
    }
}
