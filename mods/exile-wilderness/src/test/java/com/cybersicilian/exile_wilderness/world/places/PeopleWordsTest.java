package com.cybersicilian.exile_wilderness.world.places;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.geo.Voice;
import com.cybersicilian.exile_wilderness.geo.Voices;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The land's words come from Exile Core's name engine, one culture a voice (docs/naming.md). */
class PeopleWordsTest {
    static final Peoples PEOPLES = Peoples.load(Path.of("../exile-core/src/main/resources/data/exile_core/exile/naming"));
    static final Path VOICES = Path.of("src/main/resources/data/exile_wilderness/geography/voices.json");
    static final List<String> CULTURES = List.of("settler", "starwatch", "artificer", "hollowed");

    @Test
    void everyCultureNamesLandAndPlaces() {
        for (String c : CULTURES) {
            for (String recipe : List.of("stem", "place")) {
                Set<String> seen = new HashSet<>();
                for (long h = 0; h < 2_000; h++) {
                    String w = PeopleWords.word(PEOPLES, c, recipe, Seeded.hash(3, (int) h, 0, 7));
                    assertTrue(w.matches("[A-Z][a-z]+"), c + " " + recipe + ": '" + w + "'");
                    assertEquals(w, PeopleWords.word(PEOPLES, c, recipe, Seeded.hash(3, (int) h, 0, 7)));
                    seen.add(w);
                }
                assertTrue(seen.size() > 800, c + " " + recipe + ": " + seen.size() + " distinct of 2000");
            }
        }
    }

    @Test
    void theTablesAnswerForWhatTheEngineLacks() {
        assertEquals("", PeopleWords.word(PEOPLES, "nobody", "stem", 1));
        assertEquals("", PeopleWords.word(PEOPLES, "settler", "deeds", 1));
        assertEquals("", PeopleWords.word(Peoples.EMPTY, "settler", "stem", 1));
    }

    @Test
    void voicesAskTheEngineFirst() throws Exception {
        Voices voices = Voices.parse(JsonParser.parseString(Files.readString(VOICES)).getAsJsonObject(), null,
                (voice, recipe, h) -> PeopleWords.word(PEOPLES, voice, recipe, h));
        for (long h = 0; h < 50; h++) {
            Voice v = voices.get("settler");
            assertEquals(Voice.capitalise(PeopleWords.word(PEOPLES, "settler", "stem", h)), v.word("stem", h));
        }
    }
}
