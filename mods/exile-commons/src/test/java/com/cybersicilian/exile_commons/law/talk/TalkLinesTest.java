package com.cybersicilian.exile_commons.law.talk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Every line and button the law's talk builds has its words (docs/crime/talk.md). */
class TalkLinesTest {
    @Test
    void everyKeyHasWords() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/exile_commons/lang/en_us.json"))).getAsJsonObject();
        for (String key : TalkLines.all()) assertTrue(lang.has(key), key);
    }

    @Test
    void keysAreUniqueAndUnderOneRoot() {
        List<String> all = TalkLines.all();
        assertEquals(all.size(), new HashSet<>(all).size());
        for (String key : all) assertTrue(key.startsWith(TalkLines.ROOT), key);
    }
}
