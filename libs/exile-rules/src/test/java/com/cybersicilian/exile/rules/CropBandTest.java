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
}
