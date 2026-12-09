package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_commons.town.TopicLines;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Every line a topic can pick has its words (#1810). */
class TownTopicsTest {
    @Test
    void everyLineHasWords() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/exile_commons/lang/en_us.json"))).getAsJsonObject();
        List<String> trades = new ArrayList<>(TopicLines.TRADES);
        trades.add("other");
        for (String t : trades) has(lang, "work." + t, TopicLines.WORK_LINES);
        has(lang, "advice", TopicLines.ADVICE_LINES);
        for (String sky : List.of("clear", "rain", "storm", "night")) has(lang, "weather." + sky, TopicLines.WEATHER_LINES);
    }

    private static void has(JsonObject lang, String what, int lines) {
        for (int i = 1; i <= lines; i++) {
            String key = "exile_commons.topic." + what + "." + i;
            assertTrue(lang.has(key), key);
        }
    }
}
