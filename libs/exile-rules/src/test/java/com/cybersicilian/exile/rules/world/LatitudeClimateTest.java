package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LatitudeClimateTest {
    private static final double R = 3189;
    private static final LatitudeClimate FULL = new LatitudeClimate(0.75, 0.75, -0.75, 1200, 1800);

    @Test
    void latitudeRunsFromTheNorthPoleAtTheCentreToTheSouthPoleAtTheRim() {
        assertEquals(90, LatitudeClimate.latitude(0, R), 1e-9);
        assertEquals(0, LatitudeClimate.latitude(Math.PI * R / 2, R), 1e-9);
        assertEquals(-90, LatitudeClimate.latitude(Math.PI * R, R), 1e-9);
        assertEquals(-90, LatitudeClimate.latitude(Math.PI * R + 500, R), 1e-9);
        assertEquals(90, LatitudeClimate.latitude(4000, 0), 1e-9);
    }

    @Test
    void bothPolesAreColdAndTheEquatorHot() {
        assertEquals(-0.75, FULL.target(90), 1e-9);
        assertEquals(-0.75, FULL.target(-90), 1e-9);
        assertEquals(0.75, FULL.target(0), 1e-9);
        assertEquals(0, FULL.target(60), 1e-9);
        assertTrue(FULL.target(30) > FULL.target(45));
    }

    @Test
    void theHomeGroundKeepsTheMapsOwnClimate() {
        assertEquals(0.1, FULL.temperature(0.1, 0, R), 1e-9);
        assertEquals(0.1, FULL.temperature(0.1, 1200, R), 1e-9);
        assertEquals(0.375, FULL.share(2100), 1e-9);
        assertEquals(0.75, FULL.share(3000), 1e-9);
    }

    @Test
    void theEquatorRingReadsHotAndTheSouthPoleFrozenWhateverTheNoise() {
        double equator = Math.PI * R / 2, south = Math.PI * R - 100;
        assertTrue(FULL.temperature(-0.6, equator, R) > 0.4);
        assertTrue(FULL.temperature(0.6, south, R) < -0.3);
        assertEquals(-0.6, new LatitudeClimate(0, 0.75, -0.75, 0, 0).temperature(-0.6, equator, R), 1e-9);
    }
}
