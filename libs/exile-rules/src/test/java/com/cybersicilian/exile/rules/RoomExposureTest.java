package com.cybersicilian.exile.rules;

import static com.cybersicilian.exile.rules.DampExposure.Material.*;
import static com.cybersicilian.exile.rules.DryExposure.Risk.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class RoomExposureTest {
    private static RoomExposure air(double t, double humidity) {
        return RoomExposure.of(true, new RoomClimate.Reading(t, humidity));
    }

    @Test void hotDampSpeedsOnlyDecayAndCorrosion() {
        for (var m : new DampExposure.Material[]{TIMBER, ROT, STRAW, THATCH, IRON, COPPER}) {
            assertEquals(1, air(25.99, .66).progress(m));
            assertEquals(2, air(26, .66).progress(m));
            assertEquals(2, air(40, 1).progress(m));
            assertEquals(0, air(40, .65).progress(m));
            assertEquals(0, air(0, 1).progress(m));
        }
        for (var m : new DampExposure.Material[]{DIRT, GRAVEL, MASONRY}) assertEquals(1, air(29, .8).progress(m));
    }

    @Test void weightedMinutesRespectSharedWallsPausesAndOldSaves() {
        long old = (1200L << 8) | 7;
        long next = DampExposure.sample(old, 2400, air(30, .8).progress(TIMBER));
        assertEquals(9, DampExposure.minutes(next));
        assertEquals(next, DampExposure.sample(next, 2450, 2));
        assertEquals(next, DampExposure.sample(next, 3600, air(-1, .8).progress(TIMBER)));
        assertEquals(10, DampExposure.minutes(DampExposure.sample(next, 9999999, air(18, .8).progress(TIMBER))));
        assertEquals(255, DampExposure.minutes(DampExposure.sample(254, 1200, 2)));
    }

    @Test void rotThresholdsTakeHalfAsManyHotSamples() {
        for (var m : new DampExposure.Material[]{TIMBER, ROT}) for (long key = 1; key <= 500; key++) {
            int delay = m.minutes(key);
            long clock = 0;
            int checks = 0;
            while (DampExposure.minutes(clock) < delay && checks < 41) {
                clock = DampExposure.sample(clock, ++checks * 1200L, air(30, .8).progress(m));
            }
            assertEquals((delay + 1) / 2, checks);
        }
    }

    @Test void highHeatAndFreezingSuspendMushrooms() {
        assertFalse(air(0, .9).mushroomGrowth());
        assertTrue(air(1, .9).mushroomGrowth());
        assertTrue(air(39.99, .9).mushroomGrowth());
        assertFalse(air(40, .9).mushroomGrowth());
        assertFalse(air(20, .65).mushroomGrowth());
    }

    @Test void drySurfacesNeedParchedAirAndHeatSpeedsMoistureLoss() {
        for (var m : new DampExposure.Material[]{MUD, SPONGE, MOSS}) {
            assertEquals(0, air(0, .1).progress(m));
            assertEquals(1, air(25.99, .1).progress(m));
            assertEquals(2, air(26, .149).progress(m));
            assertEquals(0, air(26, .15).progress(m));
        }
    }

    @Test void fireBandsRespectCuringAndRoomBoundaries() {
        assertEquals(NONE, air(25.99, .15).fire());
        assertEquals(NONE, air(40, .3).fire());
        assertEquals(HOT_DRY, air(26, .15).fire());
        assertEquals(HOT_DRY, air(50, .299).fire());
        assertEquals(PARCHED, air(20, .149).fire());
        assertEquals(HOT_PARCHED, air(26, .149).fire());
        for (double h : new double[]{.1, .2, .8}) {
            var outside = RoomExposure.of(false, new RoomClimate.Reading(45, h));
            assertEquals(NONE, outside.fire());
            for (var m : DampExposure.Material.values()) assertEquals(0, outside.progress(m));
        }
    }

    @Test void hotFuelRecoversAndNeverOverridesImmunity() {
        long first = DryExposure.fuel(0, 1200, HOT_PARCHED);
        assertEquals(20, DryExposure.odds(20, first, 1200));
        long second = DryExposure.fuel(first, 2400, HOT_PARCHED);
        assertEquals(60, DryExposure.odds(20, second, 2400));
        assertEquals(15, DryExposure.odds(5, second, 2400));
        assertEquals(120, DryExposure.odds(60, second, 2400));
        assertEquals(Integer.MAX_VALUE, DryExposure.odds(Integer.MAX_VALUE, second, 2400));
        assertEquals(0, DryExposure.odds(0, second, 2400));
        assertEquals(20, DryExposure.odds(20, second, 3900));
        long cool = DryExposure.fuel(second, 3600, PARCHED);
        assertEquals(40, DryExposure.odds(20, cool, 3600));
        long warm = DryExposure.fuel(cool, 4800, HOT_DRY);
        assertEquals(30, DryExposure.odds(20, warm, 4800));
        assertEquals(0, DryExposure.fuel(warm, 6000, NONE));
    }

    @Test void duplicateRoomsNeverStackAndLongSpellsDoNotOverflow() {
        long sample = 0;
        for (int i = 1; i <= 400; i++) {
            long tick = i * 1200L;
            sample = DryExposure.fuel(sample, tick, HOT_DRY);
            assertEquals(i < 3 ? 20 : 30, DryExposure.odds(20, sample, tick));
            long hotter = DryExposure.fuel(sample, tick, HOT_PARCHED);
            assertEquals(i < 2 ? 20 : 60, DryExposure.odds(20, hotter, tick));
            assertEquals(hotter, DryExposure.fuel(hotter, tick + 10, PARCHED));
            sample = hotter;
        }
    }
}
