package com.cybersicilian.exile_wilderness.world.reef;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ReefProfileTest {
    private static final int SEA = 63, FLOOR = 40;

    @Test
    void crestStandsUnderTheSurfaceAndTheLagoonBehindItIsDeeper() {
        assertEquals(SEA - 2, ReefProfile.top(0, SEA, FLOOR));
        assertTrue(ReefProfile.top(0.3, SEA, FLOOR) < ReefProfile.top(0, SEA, FLOOR));
        for (double n = -1; n <= 1; n += 0.01) {
            int top = ReefProfile.top(n, SEA, FLOOR);
            assertTrue(top >= FLOOR && top <= SEA - 2, "n " + n);
        }
    }

    @Test
    void theDropOffIsTheSeasOwnFloorAtTheCrestsFoot() {
        assertEquals(FLOOR, ReefProfile.top(-0.11, SEA, FLOOR));
        assertTrue(ReefProfile.top(-0.09, SEA, FLOOR) - FLOOR > 15);
        assertEquals(FLOOR, ReefProfile.top(0.9, SEA, FLOOR));
    }

    @Test
    void deepOceanIsLeftAlone() {
        assertEquals(SEA - 45, ReefProfile.top(0, SEA, SEA - 45));
    }
}
