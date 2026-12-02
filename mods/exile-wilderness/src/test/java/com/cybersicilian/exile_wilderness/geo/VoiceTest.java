package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VoiceTest {
    private static final List<String> FEATURES = List.of("river", "lake", "peak", "settlement_river", "settlement_lake",
            "settlement_coast", "settlement_high", "settlement_wood", "settlement_marsh", "settlement",
            "skerry", "islet", "isle", "island", "land");

    @Test
    void seamsAreTidied() {
        assertEquals("Milley", Voice.glue("Mill", "ley"));
        assertEquals("Ashford", Voice.apply("%sford", "Ash"));
        assertEquals("Witchridge Dale", Voice.apply("%sdale", "Witchridge"));
        assertEquals("Silverhallow", Voice.apply("%ston", "Silverhallow"));
        assertEquals("Giantshaw", Voice.apply("%sham", "Giantshaw"));
        assertEquals("Kestrelham", Voice.apply("%sham", "Kestrel"));
        assertEquals("the Greywether Fells", Voice.apply("the %s Fells", "Greywether"));
        assertEquals("Selaena", Voice.glue("Selae", "ena"));
        assertEquals("Raaon", Voice.collapse("Raaaon"));
        assertEquals("Lake Oriel", Voice.collapse("Lake Orieael"));
        assertEquals("Thaleion", Voice.collapse("Thaleion"));
    }

    @Test
    void wordsAreAPureFunctionOfTheHash() {
        Voice v = GeoFixtures.voices().get("settler");
        for (long h = 0; h < 50; h++) {
            assertEquals(v.word("stem", h), v.word("stem", h));
        }
    }

    @Test
    void everyVoiceNamesEveryFeatureAndRegionKind() {
        Voices voices = GeoFixtures.voices();
        for (Voice v : voices.all()) {
            for (long h = 0; h < 200; h++) {
                String stem = v.word("stem", h);
                assertTrue(Character.isUpperCase(stem.charAt(0)), stem);
                for (RegionKind k : RegionKind.values()) {
                    check(voices.name(v, k.id, stem, h));
                }
                for (String f : FEATURES) {
                    check(voices.name(v, f, stem, h));
                }
            }
        }
    }

    private static void check(String name) {
        assertFalse(name.isBlank());
        assertFalse(name.contains("%s"), name);
        assertFalse(name.matches("(?i).*([a-z])\\1\\1.*"), name);
        assertFalse(name.matches("(?i).*[aeiou]{4}.*"), name);
    }

    @Test
    void stemsVaryEnough() {
        Voices voices = GeoFixtures.voices();
        for (Voice v : voices.all()) {
            Set<String> seen = new HashSet<>();
            for (long h = 0; h < 500; h++) {
                seen.add(v.word("stem", Seeded.hash(99, (int) h, 0, 5)));
            }
            assertTrue(seen.size() > 60, v.id() + " made only " + seen.size() + " stems in 500");
        }
    }

    @Test
    void ringsPickTheirVoices() {
        Voices voices = GeoFixtures.voices();
        for (long h = 0; h < 100; h++) {
            assertEquals("settler", voices.forRing("wake", Seeded.hash(1, (int) h, 0, 0)).id());
        }
        Set<String> outer = new HashSet<>();
        for (long h = 0; h < 200; h++) {
            outer.add(voices.forRing("outlands", Seeded.hash(1, (int) h, 0, 0)).id());
        }
        assertEquals(Set.of("starwatch", "artificer"), outer);
        assertEquals("starwatch", new Voices(Map.of("starwatch", voices.get("starwatch")), "starwatch", Map.of())
                .forRing("anything", 3).id());
    }

    @Test
    void landmarksAreNamedFromTheLandsTables() {
        // Their people are named by Exile Core's engine (world/landmark/LandmarkNamesTest); voices only name places.
        Voices voices = GeoFixtures.voices();
        for (String culture : List.of("settler", "starwatch", "artificer", "hollowed")) {
            Voice v = voices.get(culture);
            assertEquals(culture, v.id(), "every landmark culture has its own voice");
            assertFalse(v.hasForm("person"), culture + " still carries a person form");
            for (long h = 0; h < 100; h++) {
                String place = v.word("place", h);
                check(place);
                assertTrue(Character.isUpperCase(place.charAt(0)), place);
            }
        }
        // A Settler landmark's place is a compound of the old tables (Ashford, Wethermere), not a bare stem.
        assertTrue(voices.get("settler").word("place", 5).matches("[A-Z][a-z]+(ford|holm|wick|stead|mere|by|ridge|fall|hollow|watch|cote|ley)"));
    }
}
