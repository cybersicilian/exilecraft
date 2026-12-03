package com.cybersicilian.exile.rules.defence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ListeningTest {
    @Test
    void aDrumHearsDiggingWithinItsRangeAndNoFurther() {
        assertTrue(Listening.hears(0, -3, 0));
        assertTrue(Listening.hears(Listening.RANGE, 0, 0));
        assertTrue(Listening.hears(16, -8, 16), "24 blocks off, through the ground");
        assertFalse(Listening.hears(Listening.RANGE, -1, 0));
        assertFalse(Listening.hears(20, 0, 20));
    }

    @Test
    void theSignalIsStrongestCloseByAndNeverZeroInRange() {
        assertEquals(15, Listening.signal(0));
        assertEquals(15, Listening.signal(1));
        assertEquals(8, Listening.signal(12));
        assertEquals(1, Listening.signal(Listening.RANGE));
        assertEquals(0, Listening.signal(Listening.RANGE + 0.5));
        for (int d = 0; d < Listening.RANGE; d++) {
            assertTrue(Listening.signal(d) >= Listening.signal(d + 1), "a nearer dig is never quieter");
        }
        assertThrows(IllegalArgumentException.class, () -> Listening.signal(-1));
    }

    @Test
    void theNeedleTurnsAnticlockwiseFromNorth() {
        assertEquals(0, Listening.turn(0, -5), 1e-6);
        assertEquals(0.25, Listening.turn(-5, 0), 1e-6);
        assertEquals(0.5, Listening.turn(0, 5), 1e-6);
        assertEquals(0.75, Listening.turn(5, 0), 1e-6);
        assertEquals(0.875, Listening.turn(3, -3), 1e-6);
        assertEquals(0, Listening.turn(0, 0), 1e-6);
    }
}
