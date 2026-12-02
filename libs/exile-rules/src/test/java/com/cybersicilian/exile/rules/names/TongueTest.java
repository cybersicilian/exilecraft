package com.cybersicilian.exile.rules.names;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The shipped tongues (Exile Core's data/exile_core/exile/tongues) and how a line in one is heard. */
class TongueTest {
    static final Path DIR = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/tongues");
    static final Map<String, Tongue> TONGUES = load();
    static final String LINE = "The chief counts our dead near Saltmarsh, and comes back with 12 new tricks.";

    static Map<String, Tongue> load() {
        Map<String, Tongue> out = new TreeMap<>();
        try (Stream<Path> files = Files.list(DIR)) {
            for (Path p : files.sorted().toList()) {
                String id = p.getFileName().toString().replace(".json", "");
                out.put(id, Tongue.parse(id, Files.readString(p), PeoplesTest.PEOPLES));
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out;
    }

    @Test
    void everyTongueLoadsAndItsKinExist() {
        assertEquals(8, TONGUES.size());
        for (Tongue t : TONGUES.values()) {
            for (String k : t.kin()) assertTrue(TONGUES.containsKey(k), t.id() + " is kin to no tongue: " + k);
            assertTrue(!t.speakers().isEmpty() || !t.cultures().isEmpty(), t.id() + " is nobody's tongue");
        }
    }

    @Test
    void aWordIsAlwaysTheSameAndSayable() {
        for (Tongue t : TONGUES.values()) {
            for (String w : List.of("water", "stone", "chief", "remember", "go", "settlement", "gold")) {
                assertEquals(t.word(w), t.word(w));
                assertEquals(t.word("raid"), t.word("Raids"), "a word's forms share its root");
                assertFalse(t.word(w).isBlank(), t.id() + " has no word for " + w);
            }
        }
        assertNotEquals(TONGUES.get("warren").word("water"), TONGUES.get("deepsong").word("water"));
    }

    @Test
    void namesAndFiguresComeThroughAndTheRestDoesNot() {
        for (Tongue t : TONGUES.values()) {
            String none = t.heard(LINE, 0);
            assertTrue(none.contains("Saltmarsh") && none.contains("12"), t.id() + ": " + none);
            assertFalse(none.contains("chief") || none.contains("tricks"), t.id() + ": " + none);
            assertEquals(LINE, t.heard(LINE, 1));
            assertTrue(Character.isUpperCase(none.charAt(0)), "a sentence still opens with a capital: " + none);
        }
    }

    @Test
    void moreIsUnderstoodTheMoreIsKnown() {
        for (Tongue t : TONGUES.values()) {
            int last = -1;
            for (double known = 0; known <= 1; known += 0.1) {
                int plain = 0;
                for (String w : "we take stone from under their wall before the long night comes again".split(" ")) if (t.rank(w) < known) plain++;
                assertTrue(plain >= last, t.id() + " lost words at " + known);
                last = plain;
            }
        }
        Tongue t = TONGUES.get("warren");
        assertTrue(t.rank("water") < 0.2 && t.rank("vein") >= 0.2, "common words come first");
    }

    @Test
    void aGuessIsMarked() {
        Tongue t = TONGUES.get("cinder");
        double rank = t.rank("wildfire");
        assertEquals(List.of(new Tongue.Span("wildfire", Tongue.Sense.GUESS)), t.hear("wildfire", rank - 0.05, 0.1));
        assertEquals(Tongue.Sense.FOREIGN, t.hear("wildfire", rank - 0.2, 0.1).getFirst().sense());
    }

    @Test
    void eitherRoadLeadsAllTheWay() {
        assertEquals(0, Fluency.known(1, 0, 0));
        assertEquals(1, Fluency.known(1, 0, Fluency.FULL), "a tongue can be learned by living with it");
        assertTrue(Fluency.known(50, 0.25, 10) > Fluency.known(1, 0, 10));
        assertEquals(Tongue.COMMON, Fluency.known(Fluency.FIRST_WORDS_AT, 0, 0));
        assertEquals(1, Fluency.known(Fluency.POLYGLOT_AT, 0.5, 0), "a polyglot needs only half");
        assertEquals(1, Fluency.reading(Fluency.READER_AT, 0.75));
        assertEquals(0.5, Fluency.reading(Fluency.READER_AT, 0.5));
        assertEquals(20, Fluency.study(0, 40, true));
        assertEquals(0, Fluency.study(0, 40, false));
        assertEquals(50, Fluency.study(50, 10, true), "kin never unteaches");
    }
}
