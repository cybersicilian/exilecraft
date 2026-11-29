package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AirEffectsTest {
    private static final AirEffects FX = new AirEffects(20, 420, 0.25);

    @Test
    void cleanAirChangesNothing() {
        assertEquals(0.0, FX.pressure(0));
        assertEquals(0.0, FX.pressure(20));
        assertEquals(1.0, FX.cropGrowth(20));
    }

    @Test
    void heavyAirIsFullPressureAtTheFloorGrowth() {
        assertEquals(1.0, FX.pressure(420));
        assertEquals(1.0, FX.pressure(1e9));
        assertEquals(0.25, FX.cropGrowth(420), 1e-12);
        assertEquals(0.25, FX.cropGrowth(1e9), 1e-12);
    }

    @Test
    void midwayIsLinear() {
        assertEquals(0.5, FX.pressure(220), 1e-12);
        assertEquals(0.625, FX.cropGrowth(220), 1e-12);
    }

    @Test
    void curveNeverRises() {
        double last = 2;
        for (double air = 0; air <= 500; air += 10) {
            double g = FX.cropGrowth(air);
            assertTrue(g <= last);
            last = g;
        }
    }

    @Test
    void badParametersAreClamped() {
        AirEffects odd = new AirEffects(50, 10, 3);
        assertEquals(50, odd.heavy(), "heavy is never below clean");
        assertEquals(1.0, odd.minCropGrowth());
        assertEquals(0.0, odd.pressure(50));
        assertEquals(1.0, odd.pressure(51), "no gap between clean and heavy: a step");
    }
}
