package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.RoomClimate.Reading;
import com.cybersicilian.exile.rules.RoomClimate.Warmth;
import com.cybersicilian.exile.rules.RoomClimate.Wetness;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CropBandTest {
    static final CropBand HOT_HUMID =
            new CropBand("hot-humid", EnumSet.of(Warmth.WARM, Warmth.HOT), EnumSet.of(Wetness.DAMP));
    static final CropBand DESERT = new CropBand("desert", EnumSet.of(Warmth.WARM, Warmth.HOT), EnumSet.of(Wetness.DRY));

    static Reading biome(float temperature, double downfall) {
        return new Reading(RoomClimate.celsiusOfBiome(temperature), downfall);
    }

    @Test
    void jungleFitsHotHumidAndTaigaDoesNot() {
        assertTrue(HOT_HUMID.fits(biome(0.95f, 0.9)));
        assertFalse(HOT_HUMID.fits(biome(0.25f, 0.8)));
        assertFalse(HOT_HUMID.fits(biome(2.0f, 0.0)), "the desert is hot but dry");
    }

    @Test
    void outsideTheBandKeepsTheShare() {
        assertEquals(1.0, DESERT.growth(biome(2.0f, 0.0), 0.5));
        assertEquals(0.5, DESERT.growth(biome(0.25f, 0.8), 0.5));
        assertEquals(1.0, DESERT.growth(biome(0.25f, 0.8), 3.0), "the share is clamped to 0-1");
    }

    @Test
    void anEmptySetMeansAnyBand() {
        CropBand anyWet = new CropBand("cold", EnumSet.of(Warmth.COLD), Set.of());
        assertTrue(anyWet.fits(new Reading(2.0, 0.0)));
        assertTrue(anyWet.fits(new Reading(2.0, 1.0)));
        assertFalse(anyWet.fits(new Reading(20.0, 0.5)));
    }

    @Test
    void aHeatedGlassRoomCanStandInForTheJungle() {
        Reading tundra = biome(0.25f, 0.8);
        RoomClimate.Effects glassRoom = new RoomClimate.Effects(true, 48, 16, 2, 0, 2, 8, 16, 0, 0.0);
        Reading inside = RoomClimate.read(glassRoom, new RoomClimate.Outdoor(tundra.tempC(), tundra.humidity()), 1.0);
        assertTrue(HOT_HUMID.fits(inside), "inside: " + inside);
    }

    static final CropBand PADDY = new CropBand("paddy", EnumSet.of(Warmth.WARM, Warmth.HOT), EnumSet.of(Wetness.DAMP));
    static final CropBand DRYLAND =
            new CropBand("dryland", EnumSet.of(Warmth.WARM, Warmth.HOT), EnumSet.of(Wetness.DRY, Wetness.NORMAL));

    @Test
    void waterMakesAPlainsPaddyAndClayMakesADesertOne() {
        Reading plains = biome(0.8f, 0.4), desert = biome(2.0f, 0.0);
        assertFalse(PADDY.fits(plains), "dry rice in the plains");
        assertTrue(PADDY.fits(plains, CropBand.Ground.of(true, 1.0)), "watered rice in the plains");
        assertFalse(PADDY.fits(desert, CropBand.Ground.of(true, 1.0)), "watering lifts the desert only to normal");
        assertTrue(PADDY.fits(desert, CropBand.Ground.of(true, 0.5)), "clay holds the water: two bands wetter");
    }

    @Test
    void groundOnlyEverHelps() {
        Reading desert = biome(2.0f, 0.0), plains = biome(0.8f, 0.4);
        assertTrue(DESERT.fits(desert, CropBand.Ground.of(true, 0.5)), "watering a cactus never slows it");
        assertFalse(DESERT.fits(plains), "a desert crop in the plains");
        assertTrue(DESERT.fits(plains, CropBand.Ground.of(false, 2.5)), "sandy soil reads one drier");
        assertEquals(0.5, DESERT.growth(plains, CropBand.Ground.of(true, 1.0), 0.5));
    }

    @Test
    void dryBandsAreDroughtHardy() {
        assertTrue(DESERT.droughtHardy());
        assertTrue(DRYLAND.droughtHardy());
        assertFalse(HOT_HUMID.droughtHardy());
        assertFalse(new CropBand("any", EnumSet.of(Warmth.WARM), Set.of()).droughtHardy(), "any wetness takes damp too");
    }
}
