package com.cybersicilian.exile.rules.units;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LaserPowerTest {
    @Test
    void aPulseIsPricedOnceForItsUsefulOutput() {
        assertEquals(160, LaserPower.pulseCost(128));
        assertEquals(96, LaserPower.received(128));
        assertEquals(2, LaserPower.pulseCost(1));
        assertEquals(0, LaserPower.pulseCost(0));
        assertEquals(0, LaserPower.pulseCost(-1));
        assertEquals(2_147_483_647, LaserPower.pulseCost(1_717_986_917));
        assertEquals(0, LaserPower.pulseCost(1_717_986_918));
        assertEquals(0, LaserPower.pulseCost(Integer.MAX_VALUE));
        for (int pulse = 1; pulse <= 4096; pulse++) {
            int price = LaserPower.pulseCost(pulse);
            assertEquals(pulse, price * 80 / 100);
            assertTrue((price - 1) * 80 / 100 < pulse);
            assertTrue(LaserPower.received(pulse) * 100 <= price * 60);
        }
    }

    @Test
    void theReceiverAlwaysLosesSome() {
        assertEquals(96, LaserPower.received(128));
        assertEquals(0, LaserPower.received(1));
        assertEquals(0, LaserPower.received(-50));
        for (long fe = 1; fe < 2_000; fe++) assertTrue(LaserPower.received(fe) < fe);
    }

    @Test
    void aChargeTakesOnlyItsRoom() {
        long cap = LaserPower.buffer(LaserPower.QUANTUM_LINK_FE_PER_TICK);
        assertEquals(4_400, cap);
        assertEquals(128, LaserPower.accept(0, 128, cap));
        assertEquals(100, LaserPower.accept(cap - 100, 128, cap));
        assertEquals(0, LaserPower.accept(cap, 128, cap));
        assertEquals(0, LaserPower.accept(cap + 5, 128, cap));
    }

    @Test
    void spatialCostIsAe2sInFe() {
        assertEquals(2_000, LaserPower.spatialFe(1_000));
        assertEquals(3, LaserPower.spatialFe(1.2));
        assertEquals(0, LaserPower.spatialFe(-4));
    }

    @Test
    void theLargestSpatialTransferIsOneLaserDay() {
        assertEquals(24_576_000L, LaserPower.SPATIAL_CHARGE_FE);
        assertEquals(24_000L * 1_024, LaserPower.SPATIAL_CHARGE_FE);
        assertEquals(LaserPower.SPATIAL_CHARGE_FE, LaserPower.spatialBeamFe(LaserPower.LARGEST_SPATIAL_AE));
        assertTrue(LaserPower.spatialBeamFe(LaserPower.LARGEST_SPATIAL_AE + 1_000) > LaserPower.SPATIAL_CHARGE_FE);
    }

    @Test
    void smallerTransfersScaleDownWithAe2sCost() {
        double small = 17.0 * 17 * 17 * 1250;   // a 16-block cell at full efficiency
        long fe = LaserPower.spatialBeamFe(small);
        assertTrue(fe > 0 && fe < LaserPower.SPATIAL_CHARGE_FE / 400, "16-cell costs " + fe);
        assertEquals(0, LaserPower.spatialBeamFe(0));
        assertEquals(0, LaserPower.spatialBeamFe(-5));
        assertEquals(1, LaserPower.spatialBeamFe(1));
    }

    @Test
    void oneStockLaserWorksAnItemAboutEveryTwoSeconds() {
        assertEquals(40, LaserPower.beamWorkTicks(LaserPower.STOCK_LASER_FE_PER_TICK));   // 39 ticks give 4,992 FE
        assertTrue(39 * LaserPower.STOCK_LASER_FE_PER_TICK < LaserPower.BEAM_WORK_FE);
        assertEquals(5, LaserPower.beamWorkTicks(LaserPower.LASER_FE_PER_TICK));
        assertEquals(-1, LaserPower.beamWorkTicks(0));
    }
}
