package com.cybersicilian.exile.rules.units;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FluidFuelTest {
    @Test
    void aDieselEngineOnDiesel() {
        // Diesel Generators' small engine on diesel: 6144 su is 61.44 kW; at 24 MJ a bucket that is 0.128 mB a tick
        assertEquals(0.128, FluidFuel.mbPerTickForStress(6144, 24), 1e-9);
        assertEquals(24_000_000 / 61_440.0, FluidFuel.secondsPerBucket(61_440, 24), 1e-9);
    }

    @Test
    void richerFuelLastsLonger() {
        double ethanol = FluidFuel.mbPerTick(20_000, 12), biodiesel = FluidFuel.mbPerTick(20_000, 18);
        assertEquals(1.5, ethanol / biodiesel, 1e-9);
        assertEquals(24_000, FluidFuel.joulesPerMb(24), 1e-9);
    }

    @Test
    void perKilometre() {
        // 61.44 kW at 10 m/s spends 6144 J a metre: 6.144 MJ a km; a quarter of a 24 MJ bucket
        assertEquals(6.144, FluidFuel.megajoulesPerKm(61_440, 10), 1e-9);
        assertEquals(0, FluidFuel.megajoulesPerKm(0, 10));
        assertEquals(Double.POSITIVE_INFINITY, FluidFuel.megajoulesPerKm(1000, 0));
    }

    @Test
    void edges() {
        assertEquals(0, FluidFuel.mbPerTick(0, 10));
        assertEquals(Double.POSITIVE_INFINITY, FluidFuel.mbPerTick(1000, 0));
        assertEquals(Double.POSITIVE_INFINITY, FluidFuel.secondsPerBucket(0, 10));
    }
}
