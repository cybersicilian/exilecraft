package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.RoomClimate.Effects;
import com.cybersicilian.exile.rules.RoomClimate.Outdoor;
import com.cybersicilian.exile.rules.RoomClimate.Reading;
import com.cybersicilian.exile.rules.RoomClimate.Warmth;
import com.cybersicilian.exile.rules.RoomClimate.Wetness;
import org.junit.jupiter.api.Test;

class RoomClimateTest {
    static final Outdoor PLAINS = new Outdoor(RoomClimate.celsiusOfBiome(0.8f), 0.4);
    static final Outdoor DESERT = new Outdoor(RoomClimate.celsiusOfBiome(2.0f), 0.0);
    static final Outdoor SNOWY = new Outdoor(RoomClimate.celsiusOfBiome(0.0f), 0.5);

    /** A 4x4x3 wooden room above ground with nothing in it. */
    static Effects house(int heat, int cold) {
        return new Effects(true, 48, 16, heat, cold, 0, 0, 0, 0, 0.5);
    }

    /** A 3x3x3 room under four blocks of earth. */
    static Effects cellar(int cold) {
        return new Effects(true, 27, 9, 0, cold, 0, 0, 0, 4, 0.5);
    }

    @Test
    void biomeTemperatureMapsToCelsius() {
        assertEquals(0.0, RoomClimate.celsiusOfBiome(0.15f), 1e-6);
        assertEquals(16.25, PLAINS.tempC(), 1e-6);
        assertEquals(40.0, DESERT.tempC(), 1e-6);
    }

    @Test
    void altitudeCoolsAbove80() {
        assertEquals(RoomClimate.celsiusOfBiome(0.8f), RoomClimate.celsiusAt(0.8f, 64), 1e-6);
        // 160 blocks above y 80 is 0.2 of biome temperature, 5 °C.
        assertEquals(RoomClimate.celsiusOfBiome(0.8f) - 5.0, RoomClimate.celsiusAt(0.8f, 240), 1e-4);
    }

    @Test
    void anOpenRoomIsOutdoors() {
        Reading r = RoomClimate.read(Effects.NONE, PLAINS, 1.0);
        assertEquals(PLAINS.tempC(), r.tempC(), 1e-9);
        assertEquals(PLAINS.humidity(), r.humidity(), 1e-9);
    }

    @Test
    void aPlainsHouseIsWarmAndKeepsFoodAsBefore() {
        Reading r = RoomClimate.read(house(0, 0), PLAINS, RoomClimate.AVERAGE_SUN);
        assertEquals(Warmth.WARM, r.warmth());
        assertEquals(Spoilage.Storage.WARM, r.storage());
    }

    @Test
    void aBuriedRoomIsACellarInAnyBiome() {
        for (Outdoor out : new Outdoor[] {PLAINS, DESERT, SNOWY}) {
            Reading r = RoomClimate.read(cellar(0), out, RoomClimate.AVERAGE_SUN);
            assertEquals(Warmth.COOL, r.warmth(), "outdoors " + out);
            assertEquals(Spoilage.Storage.CELLAR, r.storage());
        }
    }

    @Test
    void iceTurnsACellarIntoAnIceboxThenAColdRoom() {
        assertEquals(Spoilage.Storage.ICEBOX, RoomClimate.read(cellar(1), PLAINS, 0.5).storage());
        assertEquals(Spoilage.Storage.COLD_ROOM, RoomClimate.read(cellar(2), PLAINS, 0.5).storage());
    }

    @Test
    void aDesertHouseIsHotUntilItIsDug() {
        assertEquals(Spoilage.Storage.HOT, RoomClimate.read(house(0, 0), DESERT, 0.5).storage());
        assertEquals(Spoilage.Storage.CELLAR, RoomClimate.read(cellar(0), DESERT, 0.5).storage());
    }

    @Test
    void aFireWarmsASmallRoomMoreThanABigOne() {
        double small = RoomClimate.read(house(1, 0), SNOWY, 0).tempC();
        Effects hall = new Effects(true, 512, 128, 1, 0, 0, 0, 0, 0, 0.5);
        double big = RoomClimate.read(hall, SNOWY, 0).tempC();
        double cold = RoomClimate.read(house(0, 0), SNOWY, 0).tempC();
        assertTrue(small > big && big > cold, small + " > " + big + " > " + cold);
    }

    @Test
    void aGlassRoofWarmsByDayOnly() {
        Effects greenhouse = new Effects(true, 48, 16, 0, 0, 0, 16, 16, 0, 0.0);
        double day = RoomClimate.read(greenhouse, SNOWY, 1.0).tempC();
        double night = RoomClimate.read(greenhouse, SNOWY, 0.0).tempC();
        assertEquals(RoomClimate.SUN_C, day - night, 1e-9);
    }

    @Test
    void waterDampensAndFireDries() {
        Effects wet = new Effects(true, 48, 16, 0, 0, 4, 0, 0, 0, 0.5);
        Effects hot = new Effects(true, 48, 16, 4, 0, 0, 0, 0, 0, 0.5);
        assertEquals(Wetness.DAMP, RoomClimate.read(wet, PLAINS, 0.5).wetness());
        assertEquals(Wetness.DRY, RoomClimate.read(hot, PLAINS, 0.5).wetness());
        assertEquals(Wetness.NORMAL, RoomClimate.read(house(0, 0), PLAINS, 0.5).wetness());
    }

    @Test
    void bandsHaveTheirEdges() {
        assertEquals(Warmth.FREEZING, Warmth.of(0));
        assertEquals(Warmth.COLD, Warmth.of(4.9));
        assertEquals(Warmth.COOL, Warmth.of(5));
        assertEquals(Warmth.WARM, Warmth.of(12));
        assertEquals(Warmth.HOT, Warmth.of(26));
    }

    @Test
    void biomeTemperatureInvertsCelsius() {
        for (float t : new float[] {0.15f, 0.8f, 1.2f, -0.5f}) {
            assertEquals(t, RoomClimate.biomeTemperatureOf(RoomClimate.celsiusOfBiome(t)), 1e-4);
        }
        // A heated cellar in the snow (18 °C) reads as plains-warm to a bee, not as the snowy biome outside.
        assertTrue(RoomClimate.biomeTemperatureOf(18) > 0.8f);
        assertEquals(RoomClimate.biomeTemperatureOf(40), RoomClimate.biomeTemperatureOf(90), 1e-6);
    }

    @Test
    void aWarmGlassRoomIsAGreenhouseWhereTheSnowOutsideStopsCrops() {
        Reading outside = RoomClimate.read(Effects.NONE, SNOWY, 1.0);
        assertFalse(outside.cropsGrow(), "frost stops crops in the open: " + outside.tempC());
        Effects glasshouse = new Effects(true, 48, 16, 1, 0, 0, 8, 16, 0, 0.0);
        Reading inside = RoomClimate.read(glasshouse, SNOWY, 1.0);
        assertTrue(inside.cropsGrow(), "a heated glass room in the snow grows them: " + inside.tempC());
        assertTrue(RoomClimate.read(Effects.NONE, PLAINS, 0.0).cropsGrow(), "plains at night are not frost");
    }

    @Test
    void heavySmogWarmsTheOutdoorsByThreeDegrees() {
        double plains = PLAINS.tempC();
        assertEquals(plains, RoomClimate.polluted(plains, 0.0), 1e-9, "clean air adds nothing");
        assertEquals(plains + 1.5, RoomClimate.polluted(plains, 0.5), 1e-9);
        assertEquals(plains + RoomClimate.POLLUTION_C, RoomClimate.polluted(plains, 1.0), 1e-9);
        assertEquals(plains + RoomClimate.POLLUTION_C, RoomClimate.polluted(plains, 4.0), 1e-9, "pressure caps at 1");
        assertEquals(40.0, RoomClimate.polluted(DESERT.tempC(), 1.0), 1e-9, "never past the cap");
        // A town at the edge of cool (11 °C) reads warm under heavy smog, and a room there is warmer for it.
        Outdoor clean = new Outdoor(11.0, 0.4), smog = new Outdoor(RoomClimate.polluted(11.0, 1.0), 0.4);
        assertEquals(Warmth.COOL, RoomClimate.read(Effects.NONE, clean, 0.5).warmth());
        assertEquals(Warmth.WARM, RoomClimate.read(Effects.NONE, smog, 0.5).warmth());
        assertTrue(RoomClimate.read(house(0, 0), smog, 0.5).tempC() > RoomClimate.read(house(0, 0), clean, 0.5).tempC());
    }
}
