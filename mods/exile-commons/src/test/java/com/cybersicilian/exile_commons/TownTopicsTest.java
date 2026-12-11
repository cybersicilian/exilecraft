package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.town.ChatterLines;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Every line a townsperson can pick has its words (TownChatter: greetings, why a shop is empty, the town's shortages). */
class TownTopicsTest {
    @Test
    void everyLineHasWords() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/exile_commons/lang/en_us.json"))).getAsJsonObject();
        for (ChatterLines.Group g : ChatterLines.all()) {
            for (int i = 1; i <= g.lines(); i++) {
                String key = "exile_commons.topic." + g.what() + "." + i;
                assertTrue(lang.has(key), key);
            }
        }
    }
}
