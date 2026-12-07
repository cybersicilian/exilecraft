package com.cybersicilian.exile.rules.sense;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FidelityTest {
    @Test
    void theCardSettlesByLevel() {
        assertEquals(Fidelity.DRIFT, Fidelity.drift(0));
        assertTrue(Fidelity.drift(20) < Fidelity.drift(0) && Fidelity.drift(20) > 0);
        assertEquals(0f, Fidelity.drift(Fidelity.STEADY));
        assertEquals(0f, Fidelity.drift(99));
    }

    @Test
    void marksGrowFinerAtEachUnlock() {
        assertEquals(90, Fidelity.tickEvery(1));
        assertEquals(45, Fidelity.tickEvery(Fidelity.WAYMARKS));
        assertEquals(15, Fidelity.tickEvery(Fidelity.STEADY));
        assertFalse(Fidelity.placesShown(19));
        assertTrue(Fidelity.placesShown(20));
        assertFalse(Fidelity.holdsNorth(98));
        assertTrue(Fidelity.holdsNorth(99));
    }

    @Test
    void farPipsDimOnlyFromNearAndFar() {
        assertEquals(1f, Fidelity.nearness(69, 1000, 1024));
        assertEquals(1f, Fidelity.nearness(70, 30, 1024));
        assertEquals(Fidelity.FAR_DIM, Fidelity.nearness(70, 1024, 1024), 1e-6);
        assertEquals(Fidelity.FAR_DIM, Fidelity.nearness(70, 5000, 1024), 1e-6);
    }

    @Test
    void vitalsReadInCoarserStepsUntrained() {
        assertEquals(0.25f, Fidelity.felt(0.01f, 0));
        assertEquals(0.5f, Fidelity.felt(0.5f, 0));
        assertEquals(0.75f, Fidelity.felt(0.51f, 0));
        assertEquals(0.625f, Fidelity.felt(0.51f, Fidelity.FINER));
        assertEquals(0.5625f, Fidelity.felt(0.51f, Fidelity.CLOSE));
        assertEquals(0.51f, Fidelity.felt(0.51f, Fidelity.EXACT));
    }

    @Test
    void emptyAndFullReadTrue() {
        for (int level : new int[]{0, 20, 45, 70, 99}) {
            assertEquals(0f, Fidelity.felt(0f, level));
            assertEquals(1f, Fidelity.felt(1f, level));
        }
    }

    @Test
    void secondNatureLooksAheadOnlyWhenMoving() {
        assertFalse(Fidelity.foresees(98));
        assertTrue(Fidelity.foresees(99));
        assertTrue(Float.isNaN(Fidelity.ahead(0.5f, 0f)));
        assertEquals(0.6f, Fidelity.ahead(0.5f, 0.1f / Fidelity.AHEAD_MS), 1e-6);
        assertEquals(0f, Fidelity.ahead(0.1f, -1f / Fidelity.AHEAD_MS));
    }
}
