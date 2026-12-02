package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Ian, 2026-12-01: "many of the locations are prefixed with 'the'. I don't like that. Also make sure there are no
 * duplicate location names." On a seeded world, every region, peak, river, lake and land round the Foundry has a name
 * of its own, and none starts with an article.
 */
class UniqueNamesTest {
    @Test
    void noFormStartsWithTheArticle() {
        for (Map.Entry<String, JsonElement> v : GeoFixtures.json("voices.json").getAsJsonObject("voices").entrySet()) {
            if (!v.getValue().getAsJsonObject().has("forms")) {
                continue;
            }
            for (Map.Entry<String, JsonElement> f : v.getValue().getAsJsonObject().getAsJsonObject("forms").entrySet()) {
                for (JsonElement p : f.getValue().getAsJsonArray()) {
                    assertTrue(!p.getAsString().toLowerCase(Locale.ROOT).startsWith("the "),
                            v.getKey() + "." + f.getKey() + ": " + p.getAsString());
                }
            }
        }
    }

    @Test
    void everyPlaceRoundTheFoundryHasItsOwnName() {
        Geography g = SeededWorld.of(7345393490440590965L).geography;
        List<String> names = new ArrayList<>();
        for (Region r : g.regionsWithin(0, 0, 2400)) {
            names.add(r.name());
            if (r.peak() != null) {
                names.add(r.peak().name());
            }
        }
        g.waterWithin(0, 0, 2400).forEach(w -> names.add(w.name()));
        g.landWithin(0, 0, 2400).forEach(l -> names.add(l.name()));
        Map<String, String> seen = new HashMap<>();
        List<String> twice = new ArrayList<>();
        for (String n : names) {
            if (n.isEmpty()) {
                continue;
            }
            assertTrue(!n.toLowerCase(Locale.ROOT).startsWith("the "), n);
            if (seen.putIfAbsent(NameBook.key(n), n) != null) {
                twice.add(n);
            }
        }
        assertTrue(seen.size() > 30, "a good few places to compare: " + seen.size());
        assertEquals(List.of(), twice, "names held twice");
    }
}
