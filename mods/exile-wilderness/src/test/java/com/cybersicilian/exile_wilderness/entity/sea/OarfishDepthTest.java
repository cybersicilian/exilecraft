package com.cybersicilian.exile_wilderness.entity.sea;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class OarfishDepthTest {
    @Test
    void stormWarningHasABoundedHorizon() {
        assertTrue(OarfishDepth.storm(true, false, 0));
        assertTrue(OarfishDepth.storm(false, true, 5999));
        assertFalse(OarfishDepth.storm(false, true, 6000));
        assertFalse(OarfishDepth.storm(false, true, -1));
        assertFalse(OarfishDepth.storm(false, false, 1));
    }

    @Test
    void staysDeepAndFollowsOnlyConnectedWater() {
        assertTrue(OarfishDepth.deep(d -> d <= 16));
        assertFalse(OarfishDepth.deep(d -> d != 4));
        assertEquals(Integer.MIN_VALUE, OarfishDepth.direction(false, d -> true));
        assertEquals(-3, OarfishDepth.direction(false, d -> d >= -3 && d <= 2));
        assertEquals(0, OarfishDepth.direction(false, d -> d >= 0 && d <= 2));
        assertEquals(2, OarfishDepth.direction(true, d -> d <= 2));
        assertEquals(0, OarfishDepth.direction(true, d -> d <= 0));
        assertEquals(8, OarfishDepth.direction(true, d -> true));
    }
}
