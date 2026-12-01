package com.cybersicilian.exile.rules.power;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BreakerTest {
    @Test
    void aShortTickIsALoadThatTookEverythingAndWantedMore() {
        assertTrue(Breaker.isShort(50, 0, 150), "took all 50, wanted 150 more");
        assertFalse(Breaker.isShort(50, 10, 150), "current was left over: the line keeps up");
        assertFalse(Breaker.isShort(50, 0, 0), "took it all and wanted no more: exactly enough");
        assertFalse(Breaker.isShort(0, 0, 150), "a dead line overloads nothing");
    }

    @Test
    void steadyOverloadTripsAfterTenSeconds() {
        int s = 0;
        for (int t = 1; t < Breaker.TRIP_STRAIN; t++) s = Breaker.strain(s, true);
        assertFalse(Breaker.trips(s), "one tick short of the limit");
        s = Breaker.strain(s, true);
        assertTrue(Breaker.trips(s));
        assertEquals(Breaker.TRIP_STRAIN, Breaker.strain(s, true), "strain stops at the limit");
    }

    @Test
    void fedTicksEaseTheStrainSoAFlickeringLoadRidesThrough() {
        int s = 0;
        for (int t = 0; t < 10 * Breaker.TRIP_STRAIN; t++) s = Breaker.strain(s, t % 2 == 0);
        assertFalse(Breaker.trips(s), "short half the time never builds up");
        assertEquals(0, Breaker.strain(0, false), "strain never goes below zero");
    }
}
