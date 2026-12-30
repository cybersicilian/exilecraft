package com.cybersicilian.exile.rules.stealth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StealthMeterTest {
    @Test
    void fillsInTenSecondsUnseen() {
        double m = 0;
        for (int s = 0; s < 9; s++) m = StealthMeter.step(m, 0, 99);
        assertFalse(StealthMeter.full(m));
        assertTrue(StealthMeter.full(StealthMeter.step(m, 0, 99)));
    }

    @Test
    void exposureFillsMoreSlowlyButDoesNotRequireConcealment() {
        assertTrue(StealthMeter.step(0, 0.3, 99) < StealthMeter.step(0, 0, 99));
        double exposed = StealthMeter.step(0, 1, 99);
        assertTrue(exposed > 0 && exposed < StealthMeter.step(0, 0, 99));
        assertEquals(1, StealthMeter.step(1, 1, 99));
    }

    @Test
    void recentHitStopsOnlyTheExposedPath() {
        assertEquals(0, StealthMeter.step(1, 1, 0));
        assertEquals(0, StealthMeter.step(0, Notice.SEEN, StealthMeter.HIT_LOCKOUT - 1));
        assertTrue(StealthMeter.step(0, 1, StealthMeter.HIT_LOCKOUT) > 0);
        assertTrue(StealthMeter.step(0, 0, 0) > 0);
    }
}
