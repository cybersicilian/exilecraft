package com.cybersicilian.exile.rules.body;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PressureTest {
    @Test void matchesTheDeepInBothDirectionsAcrossTheSeam() {
        Area deep = new Area(Integer.MIN_VALUE, Integer.MAX_VALUE, 0, 15, 0, false, 0, 24, 10, true);
        for (int depth = 0; depth <= 103; depth++) {
            assertEquals(deep.bandAt(depth), Pressure.bands(depth), "depth " + depth);
        }
        for (int depth = 84; depth >= 74; depth--) assertEquals(deep.bandAt(depth), Pressure.bands(depth));
        assertEquals(8, Pressure.bands(193));
        assertEquals(9, Pressure.bands(194));
    }

    @Test void ratingIsInclusiveAndLeaksOrMissingRatingsNeverSeal() {
        assertTrue(Pressure.sealed(800, 800, false));
        assertFalse(Pressure.sealed(801, 800, false));
        assertFalse(Pressure.sealed(80, 0, false));
        assertFalse(Pressure.sealed(80, 800, true));
    }
}
