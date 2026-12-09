package com.cybersicilian.exile_wilderness.geo.drainage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RiverHeadingTest {
    @Test
    void openWaterRunsTheWayTheLandDrains() {
        for (int h = 0; h < Channel.HEADINGS; h++) {
            double a = h * Math.PI / 8;
            assertEquals(h, RiverHeading.of((x, z) -> true, 5, -9, Math.cos(a), Math.sin(a)));
        }
    }

    @Test
    void aChannelBendsItsWaterAlongItself() {
        // The land drains south-east; the channel runs due east, seven wide.
        RiverHeading.Water east = (x, z) -> Math.abs(z) <= 3;
        for (int z = -3; z <= 3; z++) {
            byte h = RiverHeading.of(east, 0, z, 1, 1);
            double a = h * Math.PI / 8;
            assertTrue(Math.cos(a) > 0.9, "runs into the bank at " + z + ": heading " + h);
        }
        assertEquals(0, RiverHeading.of(east, 0, 0, 1, 1));
    }

    @Test
    void waterNeverRunsBackUpTheLand() {
        // Open water only upstream: it still runs downhill.
        byte h = RiverHeading.of((x, z) -> x < 0, 0, 0, 1, 0);
        assertTrue(Math.cos(h * Math.PI / 8) > 0);
        assertEquals(-1, RiverHeading.of((x, z) -> true, 0, 0, 0, 0));
    }

    @Test
    void driftAgreesWithTheWayToTheSea() {
        DrainageGrid g = DrainageTest.grid(400, 16, DrainageTest::cone);
        Channel ch = new Channel(DrainagePlan.solve(g, null, DrainageTest.config(6, 12)), 7);
        // Off a cone's middle the land falls outward all round, so what drains there drains outward.
        for (int d = 0; d < 360; d += 15) {
            int x = (int) (200 * Math.cos(Math.toRadians(d)));
            int z = (int) (200 * Math.sin(Math.toRadians(d)));
            double[] f = ch.drift(x, z);
            assertTrue(f[0] * x + f[1] * z > 0, "drifts inward at " + d);
        }
        double[] off = ch.drift(1_000_000, 0);
        assertEquals(0, Math.hypot(off[0], off[1]));
    }
}
