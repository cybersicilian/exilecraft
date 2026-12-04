package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Privileged places (docs/grove-of-einhar.md): read from data, found on the ball, their names held. */
class PrivilegedTest {
    private static final Path DATA = GeoFixtures.DATA.resolve("privileged.json");
    private static final double SPHERE = 3189;

    private static JsonObject json(String places) {
        return JsonParser.parseString("{\"places\": [" + places + "]}").getAsJsonObject();
    }

    @Test
    void theGroveOfEinharIsListedRoundTheFoundry() throws Exception {
        List<Privileged> places = Privileged.parse(JsonParser.parseString(Files.readString(DATA)).getAsJsonObject());
        Privileged grove = places.stream().filter(p -> p.id().equals("grove_of_einhar")).findFirst().orElseThrow();
        assertEquals("Grove of Einhar", grove.name());
        assertEquals(0, grove.x());
        assertEquals(0, grove.z());
        assertEquals("exile_wilderness:grove_of_einhar", grove.biome());
        assertEquals("privileged:grove_of_einhar", grove.owner());
        assertEquals("privileged/grove", grove.recordKind());
        assertEquals(64, grove.radius(), "Ian, 2026-12-03: the Grove is only about a 64-block radius");
        assertEquals("exile_frontier:grove_leaving", grove.leaving(), "Ian, 2026-12-03: a scene on first leaving it");
    }

    @Test
    void aPlaceHoldsTheBallOutToItsRadius() {
        Privileged.Lookup l = new Privileged.Lookup(List.of(new Privileged("g", "Grove", "grove", null, 0, 0, 192, null)), SPHERE);
        assertTrue(l.at(0.5, 0.5).isPresent());
        assertTrue(l.at(0, 191).isPresent(), "out from the pole the map's distance is true");
        assertTrue(l.at(-135, -135).isPresent());
        assertFalse(l.at(0, 193).isPresent());
        assertFalse(l.at(140, 140).isPresent());
    }

    @Test
    void aPlaceOffThePoleIsMeasuredOnTheBall() {
        Privileged off = new Privileged("p", "Rising Stair", "stair", null, 4000, 0, 100, null);
        Privileged.Lookup l = new Privileged.Lookup(List.of(off), SPHERE);
        assertTrue(l.at(4099, 0).isPresent(), "out from the Foundry the map is true");
        // Round the Foundry the map stretches 1 / k, k = sin(r/R)/(r/R): at 4,000 out a map step of 100 is shorter.
        assertTrue(l.at(4000, 110).isPresent(), "a map step along the rim is less than its length on the map");
        assertFalse(l.at(4000, 160).isPresent());
        Privileged.Lookup flat = new Privileged.Lookup(List.of(off), 0);
        assertFalse(flat.at(4000, 110).isPresent(), "a flat map measures straight");
    }

    @Test
    void itsNameIsHeldFromEveryDraw() {
        NameBook book = new NameBook();
        book.claim("region:0,0,0", roll -> new NameBook.Named("g", roll == 0 ? "Grove of Einhar" : "Sedge Fells"));
        book.reserve("privileged:grove_of_einhar", "Grove of Einhar");
        assertEquals("Grove of Einhar", book.held("privileged:grove_of_einhar"));
        assertEquals("Sedge Fells", book.claim("region:0,0,0",
                roll -> new NameBook.Named("g", roll == 0 ? "Grove of Einhar" : "Sedge Fells")).name(),
                "a generated place that drew it draws again");
        assertFalse(book.free("grove of einhar", "landmark:x"));
    }

    @Test
    void badListsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> Privileged.parse(json(
                "{\"id\": \"a\", \"name\": \"The Grove\", \"radius\": 10}")), "no article");
        assertThrows(IllegalArgumentException.class, () -> Privileged.parse(json(
                "{\"id\": \"a\", \"name\": \"Grove\", \"radius\": 10}, {\"id\": \"a\", \"name\": \"Wood\", \"radius\": 10}")));
        assertThrows(IllegalArgumentException.class, () -> Privileged.parse(json("{\"id\": \"a\", \"name\": \"Grove\"}")),
                "a radius");
        Privileged plain = Privileged.parse(json("{\"id\": \"a\", \"name\": \"Grove\", \"radius\": 10}")).get(0);
        assertEquals("place", plain.kind());
        assertEquals("Grove", plain.label());
        assertEquals(null, plain.biome());
    }
}
