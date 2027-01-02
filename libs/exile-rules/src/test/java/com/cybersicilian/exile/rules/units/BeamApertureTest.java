package com.cybersicilian.exile.rules.units;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class BeamApertureTest {
    @Test void acceptsOnlyTheFaceHitThroughItsWindow() {
        for (int[] n : new int[][] {{1,0},{-1,0},{0,1},{0,-1}}) {
            int a=n[0], b=n[1];
            assertTrue(BeamAperture.accepts(4*a,0,4*b,a,b));
            assertTrue(BeamAperture.accepts(4*a+b,1,4*b-a,a,b));
            assertFalse(BeamAperture.accepts(4*a,0,4*b,-a,-b));
            assertFalse(BeamAperture.accepts(4*a,0,4*b,b,-a));
            assertFalse(BeamAperture.accepts(11*a,3,11*b,a,b));
            assertFalse(BeamAperture.accepts(4*a+2*b,0,4*b-2*a,a,b));
            assertFalse(BeamAperture.accepts(0,4,0,a,b));
        }
        assertFalse(BeamAperture.accepts(3,0,3,1,1));
        assertFalse(BeamAperture.accepts(3,0,0,0,0));
        assertFalse(BeamAperture.accepts(Double.NaN,0,0,1,0));
    }

    @Test void partialDeliveryHonorsReserveAndBothBudgets() {
        assertEquals(128,BeamAperture.credit(128,0,8192,625,0));
        assertEquals(0,BeamAperture.credit(128,8192,8192,625,0));
        assertEquals(0,BeamAperture.credit(128,8191,8192,625,1));
        assertEquals(39,BeamAperture.credit(128,8153,8192,625,0));
        assertEquals(9,BeamAperture.credit(128,8153,8192,625,30));
        assertEquals(7,BeamAperture.credit(128,0,8192,7,0));
        assertEquals(0,BeamAperture.credit(128,-1,8192,7,0));
        assertEquals(0,BeamAperture.credit(128,0,8192,7,-1));
        assertEquals(0,BeamAperture.credit(128,0,8192,0,0));
        assertEquals(1,BeamAperture.credit(Long.MAX_VALUE,Long.MAX_VALUE-1,Long.MAX_VALUE,7,0));
    }
}
