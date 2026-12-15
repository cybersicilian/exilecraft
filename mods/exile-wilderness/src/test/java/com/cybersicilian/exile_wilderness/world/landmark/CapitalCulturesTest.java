package com.cybersicilian.exile_wilderness.world.landmark;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.world.landmark.LandmarkNames.Culture;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every capital names itself in a landmark culture (#3449): Grand Aester's "adherent" was missing from
 * {@link Culture}, so its start threw as soon as its ground passed the survey, failing /locate and chunk generation.
 */
class CapitalCulturesTest {
    static final Path CAPITALS = Path.of("src/main/resources/data/exile_wilderness/exile/capitals");
    static final Path VOICES = Path.of("src/main/resources/data/exile_wilderness/geography/voices.json");

    @Test
    void everyCapitalCultureIsALandmarkCulture() throws IOException {
        List<String> known = Arrays.stream(Culture.values()).map(Culture::id).toList();
        List<Path> styles;
        try (Stream<Path> files = Files.list(CAPITALS)) {
            styles = files.filter(p -> p.toString().endsWith(".json")).toList();
        }
        assertFalse(styles.isEmpty(), "no capital styles under " + CAPITALS);
        for (Path p : styles) {
            JsonObject style = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
            assertTrue(style.has("culture"), p + " names no culture");
            String culture = style.get("culture").getAsString().toLowerCase(Locale.ROOT);
            assertTrue(known.contains(culture), p.getFileName() + ": culture " + culture + " is not in LandmarkNames.Culture " + known);
        }
    }

    @Test
    void everyLandmarkCultureHasAVoice() throws IOException {
        JsonObject voices = JsonParser.parseString(Files.readString(VOICES)).getAsJsonObject().getAsJsonObject("voices");
        for (Culture c : Culture.values()) {
            assertTrue(voices.has(c.id()), "voices.json has no voice " + c.id());
        }
    }
}
