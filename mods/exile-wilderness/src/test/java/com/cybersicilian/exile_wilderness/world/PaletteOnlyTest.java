package com.cybersicilian.exile_wilderness.world;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PaletteOnlyTest {
    @Test
    void theClimateMapNeverReturnsAPaletteOnlyBiome() {
        assertTrue(PaletteOnly.nearestPaletteDistance() > PaletteOnly.worstRealDistance(),
                "from any reachable climate, the farthest real slot is still nearer than the palette point");
    }

    @Test
    void thePointLiesPastEveryReachableClimateEvenWithoutItsOffset() {
        for (float[] r : PaletteOnly.REACH) {
            assertTrue(PaletteOnly.FAR > r[1] && PaletteOnly.FAR > -r[0], "past the reach on every axis");
        }
    }

    @Test
    void theDistancesFitTheClimateMapsLongArithmetic() {
        assertTrue(PaletteOnly.nearestPaletteDistance() > 0, "no overflow");
        assertTrue(PaletteOnly.nearestPaletteDistance() < Long.MAX_VALUE / 8);
    }
}
