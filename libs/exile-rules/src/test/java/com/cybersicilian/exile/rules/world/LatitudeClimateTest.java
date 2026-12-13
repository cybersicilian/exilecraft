package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LatitudeClimateTest {
    private static final double R = 3189;
    private static final LatitudeClimate FULL = new LatitudeClimate(0.75, 0.75, -0.75, 1200, 1800);
    /** The pack's rule (rings/overworld.json): latitude only tints (Ian, 2026-12-13). */
    private static final LatitudeClimate TINT = new LatitudeClimate(LatitudeClimate.TINT, 0.75, -0.75, 0, 0);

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

    @Test
    void aTintLeansTheMapAndLosesNoBand() {
        double north = 0, equator = Math.PI * R / 2, south = Math.PI * R;
        assertTrue(TINT.tints());
        assertFalse(FULL.tints());
        // With no noise the lean is a third of a band at the most, cooler at both poles and warmer at the equator.
        assertEquals(-0.1125, TINT.temperature(0, north, R), 1e-9);
        assertEquals(-0.1125, TINT.temperature(0, south, R), 1e-9);
        assertEquals(0.1125, TINT.temperature(0, equator, R), 1e-9);
        // Snow is still found on the equator ring and hot ground at the poles: no ring's palette has to move.
        assertTrue(TINT.temperature(-0.7, equator, R) < LatitudeClimate.FROZEN_BELOW);
        assertTrue(TINT.temperature(0.8, north, R) > LatitudeClimate.HOT_ABOVE);
        assertTrue(TINT.temperature(0.8, south, R) > LatitudeClimate.HOT_ABOVE);
        LatitudeClimate most = new LatitudeClimate(LatitudeClimate.TINT_MAX, 0.75, -0.75, 0, 0);
        assertTrue(most.temperature(-0.7, equator, R) < LatitudeClimate.FROZEN_BELOW);
        assertTrue(most.temperature(0.8, north, R) > LatitudeClimate.HOT_ABOVE);
        // The same noise reads warmer on the equator than at either pole, which is all a tint does.
        assertTrue(TINT.temperature(0.2, equator, R) > TINT.temperature(0.2, north, R));
        assertTrue(TINT.temperature(0.2, equator, R) > TINT.temperature(0.2, south, R));
    }
}
