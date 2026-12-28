package com.cybersicilian.exile.rules;

import static com.cybersicilian.exile.rules.ThermalExposure.*;
import static com.cybersicilian.exile.rules.ThermalExposure.Material.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ThermalExposureTest {
    private static ThermalExposure mode(double c) { return of(true, new RoomClimate.Reading(c, .5)); }

    @Test void followsRoomPanelAndRequiresEnclosure() {
        assertEquals(FREEZE, mode(0));
        assertEquals(FREEZE, mode(-30));
        assertEquals(NONE, mode(.01));
        assertEquals(NONE, mode(25.99));
        assertEquals(THAW, mode(26));
        assertEquals(THAW, mode(39.99));
        assertEquals(STRONG_HEAT, mode(40));
        for (int t = -30; t <= 60; t++) assertEquals(NONE, of(false, new RoomClimate.Reading(t, 0)));
    }

    @Test void fluidsCycleOnlyInTheMatchingBand() {
        for (Material material : Material.values()) {
            assertEquals(0, NONE.minutes(material));
            boolean water = material == WATER || material == WATER_CAULDRON;
            assertEquals(water ? 3 : 0, FREEZE.minutes(material));
            assertEquals(!water, STRONG_HEAT.minutes(material) > 0);
            assertEquals(!water && material != PACKED_ICE, THAW.minutes(material) > 0);
        }
    }

    @Test void powderAndLayersThawBeforeDenseIce() {
        assertEquals(1, THAW.minutes(SNOW_LAYER));
        assertEquals(2, THAW.minutes(POWDER_SNOW));
        assertEquals(2, THAW.minutes(POWDER_CAULDRON));
        assertEquals(3, THAW.minutes(SNOW_BLOCK));
        assertEquals(3, THAW.minutes(ICE));
        assertEquals(2, STRONG_HEAT.minutes(ICE));
        assertEquals(6, STRONG_HEAT.minutes(PACKED_ICE));
    }

    @Test void twoRoomsCannotDoubleCountOrCarryProgressAcrossAGap() {
        long a = DampExposure.consecutive(0, 1200);
        assertEquals(a, DampExposure.consecutive(a, 1300));
        long b = DampExposure.consecutive(a, 2400);
        assertEquals(2, DampExposure.minutes(b));
        assertEquals(1, DampExposure.minutes(DampExposure.consecutive(b, 4800)));
        assertEquals(1, DampExposure.minutes(DampExposure.consecutive(b, 0)));
        assertEquals(3, DampExposure.minutes(DampExposure.consecutive(b, 3600)));
    }

    @Test void aRoomCanBeBothDampAndFreezingOrHotAndParched() {
        var out = new RoomClimate.Outdoor(16, .5);
        var cellar = RoomClimate.read(new RoomClimate.Effects(true, 27, 9, 0, 6, 3, 0, 0, 0, .5), out, 0);
        assertTrue(DampExposure.active(true, cellar));
        assertEquals(FREEZE, of(true, cellar));
        var kiln = RoomClimate.read(new RoomClimate.Effects(true, 27, 9, 12, 2, 0, 0, 0, 0, .5), out, 0);
        assertTrue(DryExposure.active(true, kiln));
        assertEquals(STRONG_HEAT, of(true, kiln));
    }

    @Test void aStoreOfIceCanKeepABurnerFromThawingIt() {
        var outside = new RoomClimate.Outdoor(16, .5);
        for (int heat : new int[]{1, 9, 11}) {
            var air = RoomClimate.read(new RoomClimate.Effects(true, 36, 9, heat, 5, 0, 0, 0, 0, .5), outside, 0);
            assertEquals(14.5 + (heat - 5) * 5, air.tempC(), 0.001);
            assertEquals(heat == 1 ? FREEZE : heat == 9 ? THAW : STRONG_HEAT, of(true, air));
        }
    }
}
