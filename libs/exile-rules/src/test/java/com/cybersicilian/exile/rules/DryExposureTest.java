package com.cybersicilian.exile.rules;

import static com.cybersicilian.exile.rules.DampExposure.INTERVAL;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DryExposureTest {
    @Test void curingDoesNotRequireAParchedRoom() {
        for (double humidity : new double[]{0.15, 0.20, 0.299}) {
            var air = new RoomClimate.Reading(35, humidity);
            assertEquals(RoomClimate.Wetness.DRY, air.wetness());
            assertFalse(DryExposure.active(true, air));
        }
        var air = new RoomClimate.Reading(12, 0.14999);
        assertTrue(DryExposure.active(true, air));
        assertFalse(DryExposure.active(false, air));
        assertFalse(DampExposure.active(true, air));
    }

    private long three() {
        long sample = 0;
        for (int i = 1; i <= 3; i++) {
            sample = DryExposure.fuel(sample, i * INTERVAL);
            assertEquals(sample, DryExposure.fuel(sample, i * INTERVAL + 1));
            assertEquals(i, DampExposure.minutes(sample));
            if (i < 3) assertEquals(5, DryExposure.odds(5, sample, i * INTERVAL));
        }
        return sample;
    }

    @Test void increasesBothWoodRatingsButRespectsImmunityAndCaps() {
        long sample = three();
        assertEquals(10, DryExposure.odds(5, sample, 3600));
        assertEquals(40, DryExposure.odds(20, sample, 3600));
        assertEquals(90, DryExposure.odds(60, sample, 3600));
        assertEquals(0, DryExposure.odds(0, sample, 3600));
        assertEquals(Integer.MAX_VALUE, DryExposure.odds(Integer.MAX_VALUE, sample, 3600));
        assertEquals(20, DryExposure.odds(20, 0, 3600));
    }

    @Test void recoveryAfterOneMissedScanIncludingQueueSlack() {
        long sample = three();
        assertEquals(40, DryExposure.odds(20, sample, 4800 + 256));
        for (long tick : new long[]{0, 3599, 5100, 9999999999L}) {
            assertEquals(20, DryExposure.odds(20, sample, tick));
            assertEquals(1, DampExposure.minutes(DryExposure.fuel(sample, tick)));
        }
    }

    @Test void dryMaterialsHaveStaggeredDelays() {
        for (int i = -250; i < 250; i++) {
            check(DampExposure.Material.MUD, i, 3, 5);
            check(DampExposure.Material.SPONGE, i, 10, 20);
            check(DampExposure.Material.MOSS, i, 12, 24);
        }
    }

    private static void check(DampExposure.Material m, long position, int low, int high) {
        int minutes = m.minutes(position);
        assertTrue(minutes >= low && minutes <= high);
    }
}
