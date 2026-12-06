package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class LumberTest {
    @Test
    void aSawGetsSixPlanksWhereTheGridGetsFour() {
        assertEquals(6, Lumber.SAWHORSE.yield(4));
        assertEquals(6, Lumber.CRANK_SAWMILL.yield(4));
    }

    @Test
    void theYieldFollowsTheGrid() {
        assertEquals(3, Lumber.SAWHORSE.yield(2), "a grid cut to two planks gives three at the horse");
        assertEquals(1, Lumber.SAWHORSE.yield(1), "never less than the hand recipe");
        assertEquals(0, Lumber.SAWHORSE.yield(0), "nothing from nothing");
    }

    @Test
    void theMillGivesSawdustAndTakesAStack() {
        assertEquals(1, Lumber.CRANK_SAWMILL.byproducts());
        assertEquals(0, Lumber.SAWHORSE.byproducts());
        assertEquals(64, Lumber.CRANK_SAWMILL.batch());
        assertEquals(1, Lumber.SAWHORSE.batch());
    }

    @Test
    void progressRunsToOne() {
        assertEquals(0.4, Lumber.SAWHORSE.progress(2), 1e-9);
        assertEquals(1.0, Lumber.SAWHORSE.progress(9));
        assertEquals(1.0, new Rung("auto", 0, 1, 1, 0, 1).progress(0));
    }

    @Test
    void aBadRungIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Rung("bad", -1, 1, 1, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Rung("bad", 1, 1, 0, 0, 1));
    }
}
