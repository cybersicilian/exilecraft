package com.cybersicilian.exile_wilderness.world.rings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.world.rings.ClimateMatch.Niche;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ClimateMatchTest {
    // Map parameters: temperature, humidity, continentalness, erosion, weirdness.
    static final Niche SNOWY_TAIGA = new Niche(new double[] {-0.8, 0.2, 0.3, 0.2, 0.1}, -0.5, 0.4, true);
    static final Niche SNOWY_PLAINS = new Niche(new double[] {-0.8, -0.3, 0.3, 0.4, 0.0}, 0.0, 0.5, true);
    static final Niche FOREST = new Niche(new double[] {0.0, 0.1, 0.3, 0.2, 0.1}, 0.7, 0.8, false);
    static final Niche DESERT = new Niche(new double[] {0.8, -0.8, 0.4, 0.3, 0.0}, 2.0, 0.0, false);
    static final Niche SWAMP = new Niche(new double[] {0.2, 0.6, 0.1, 0.7, 0.0}, 0.8, 0.9, false);
    static final Niche WET_FLATS = new Niche(new double[] {0.1, 0.5, 0.1, 0.6, 0.0}, 0.7, 0.9, false);
    static final Niche HIGHLANDS = new Niche(new double[] {0.1, 0.4, 0.8, -0.6, 0.6}, 0.7, 0.8, false);

    @Test
    void snowStandsInForSnowNotForDesert() {
        Map<String, Niche> n = Map.of("snowy_plains", SNOWY_PLAINS, "desert", DESERT, "forest", FOREST);
        assertEquals("snowy_plains", ClimateMatch.nearest(SNOWY_TAIGA, n.keySet(), n::get, 1, 0).get(0));
    }

    @Test
    void groundShapeSeparatesBiomesOfOneClimate() {
        // Same temperature and rain: the low, eroded flats fit a swamp; the high, rough highlands don't.
        Map<String, Niche> n = Map.of("wet_flats", WET_FLATS, "highlands", HIGHLANDS);
        assertEquals("wet_flats", ClimateMatch.nearest(SWAMP, n.keySet(), n::get, 1, 0).get(0));
        assertTrue(ClimateMatch.distance(SWAMP, WET_FLATS) < ClimateMatch.distance(SWAMP, HIGHLANDS));
    }

    @Test
    void snowBreakNeverFits() {
        assertFalse(ClimateMatch.fits(FOREST, SNOWY_PLAINS));
        assertFalse(ClimateMatch.fits(SNOWY_TAIGA, DESERT));
        assertTrue(ClimateMatch.fits(SWAMP, WET_FLATS));
    }

    @Test
    void slackKeepsCloseFitsOnly() {
        Map<String, Niche> n = Map.of("wet_flats", WET_FLATS, "forest", FOREST, "desert", DESERT);
        List<String> near = ClimateMatch.nearest(SWAMP, n.keySet(), n::get, 3, 0.6);
        assertEquals("wet_flats", near.get(0));
        assertFalse(near.contains("desert"));
    }

    @Test
    void unseenBiomeIsJudgedOnItsOwnClimate() {
        Niche unseenCold = new Niche(null, -0.3, 0.4, true);
        Map<String, Niche> n = Map.of("snowy_plains", SNOWY_PLAINS, "forest", FOREST);
        assertEquals("snowy_plains", ClimateMatch.nearest(unseenCold, n.keySet(), n::get, 1, 0).get(0));
    }

    @Test
    void noCandidatesGivesNothing() {
        assertTrue(ClimateMatch.nearest(FOREST, List.<String>of(), k -> FOREST, 3, 0.5).isEmpty());
    }

    @Test
    void slotSharersAreTheFittingOnesNearestFirst() {
        // Slot sharing (docs/biome-expansion.md): the swamp's slot takes the wet flats beside it, never the
        // desert or the snow, and the cap keeps the nearest.
        Map<String, Niche> n = Map.of("wet_flats", WET_FLATS, "forest", FOREST, "desert", DESERT, "snowy_plains", SNOWY_PLAINS);
        List<String> sharers = ClimateMatch.within(SWAMP, List.of("desert", "forest", "snowy_plains", "wet_flats"), n::get,
                ClimateMatch.FITS, 5);
        assertEquals("wet_flats", sharers.get(0));
        assertFalse(sharers.contains("desert"));
        assertFalse(sharers.contains("snowy_plains"));
        assertEquals(List.of("wet_flats"), ClimateMatch.within(SWAMP, n.keySet(), n::get, ClimateMatch.FITS, 1));
    }

    @Test
    void paletteOnlyBiomesTakeTheirPlacesFirst() {
        // #1659: an unseen biome with the slot's very climate scores 0 (own part doubled), so a palette-only biome on
        // the slot's own ground, a little warmer, lost every place to such lookalikes and never appeared.
        Niche unseen = new Niche(null, SWAMP.temperature(), SWAMP.downfall(), SWAMP.snowy());
        Niche fen = new Niche(SWAMP.map(), SWAMP.temperature() - 0.4, SWAMP.downfall(), SWAMP.snowy());
        Map<String, Niche> n = Map.of("lookalike_a", unseen, "lookalike_b", unseen, "fen", fen, "desert", DESERT);
        List<String> names = List.of("desert", "fen", "lookalike_a", "lookalike_b");
        assertEquals(List.of("lookalike_a", "lookalike_b"), ClimateMatch.within(SWAMP, names, n::get, ClimateMatch.FITS, 2));
        assertEquals(List.of("fen", "lookalike_a"),
                ClimateMatch.within(SWAMP, names, n::get, ClimateMatch.FITS, 2, "fen"::equals));
        // Going first is no way past the reach: the desert stays out even when it is preferred.
        assertFalse(ClimateMatch.within(SWAMP, names, n::get, ClimateMatch.FITS, 4, c -> true).contains("desert"));
    }
}
