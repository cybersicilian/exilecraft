package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DressingTest {
    @Test
    void theRungsGiveWhatCreatesRecipeGuarantees() {
        assertEquals(1, Dressing.SPALLING.yield(1), "one raw ore, one crushed ore");
        assertEquals(1, Dressing.CRANK_STAMP_MILL.yield(1));
        assertEquals(9, Dressing.ROCKER_BOX.yield(9), "a crushed ore washes into the nuggets fan washing guarantees");
        assertEquals(0, Dressing.ROCKER_BOX.yield(0), "nothing from nothing");
    }

    @Test
    void theRungsDifferBySetup() {
        assertEquals(1, Dressing.SPALLING.byproducts(), "gangue");
        assertEquals(0, Dressing.ROCKER_BOX.byproducts(), "the light rock washes away");
        assertEquals(1, Dressing.CRANK_STAMP_MILL.byproducts(), "gravel");
        assertEquals(1, Dressing.SPALLING.batch());
        assertEquals(1, Dressing.ROCKER_BOX.batch());
        assertEquals(64, Dressing.CRANK_STAMP_MILL.batch(), "a stack under the stamps");
        assertTrue(Dressing.CRANK_STAMP_MILL.strokes() < Dressing.SPALLING.strokes(), "the cam does the lifting");
    }
}
