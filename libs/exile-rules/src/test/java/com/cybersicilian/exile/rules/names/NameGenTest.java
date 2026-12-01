package com.cybersicilian.exile.rules.names;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** Each generator on its own, and the spelling rules every word passes. */
class NameGenTest {
    static final String CULTURE = """
            {"corpora": {"m": ["Tobin", "Perrin", "Garrick", "Oswin", "Brannoc", "Corwen", "Marten", "Dunstan"]},
             "parts": {
               "given_male": {"kind": "list", "corpus": "m"},
               "given_female": ["Mara"],
               "chain": {"kind": "markov", "corpus": "m", "order": 2, "min": 3, "max": 9},
               "sounds": {"kind": "phonetic", "onsets": ["b", "d", "k"], "nuclei": ["a", "o"], "codas": ["n", "r"],
                          "syllables": {"2": 1}, "onset_chance": 1, "coda_chance": 1},
               "family": {"kind": "derived", "from": "given_male", "forms": ["%sson"]},
               "loop": {"kind": "derived", "from": "loop", "forms": ["%s"]},
               "place": {"kind": "syllabic", "slots": [{"parts": ["Mill"]}, {"parts": ["ley"]}]}},
             "forms": {"person": ["{given} {family}"], "twice": ["{given} {given}"]}}""";
    static final Peoples ONE = Peoples.parse(List.of("{\"populations\": {\"all\": {\"cultures\": [\"one\"]}}}"),
            Map.of("one", CULTURE));

    static String word(String part, long seed) {
        return ONE.word("one", part, new SplittableRandom(seed));
    }

    @Test
    void derivedWordsJoinTheirSeams() {
        assertEquals("Milley", word("place", 1));
        String son = ONE.person("all", Sex.MALE, new SplittableRandom(4));
        assertTrue(son.matches("[A-Z][a-z]+ [A-Z][a-z]+son"), son);
        assertEquals("Mara", ONE.person("all", Sex.FEMALE, new SplittableRandom(4)).split(" ")[0]);
    }

    @Test
    void theMarkovChainMakesNewNamesFromItsCorpus() {
        Set<String> corpus = Set.of("Tobin", "Perrin", "Garrick", "Oswin", "Brannoc", "Corwen", "Marten", "Dunstan");
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            String w = word("chain", i);
            assertFalse(corpus.contains(w), w);
            seen.add(w);
        }
        // Eight names make only a handful of new ones; the shipped corpora make thousands (PeoplesTest).
        assertTrue(seen.size() >= 5, "chain words: " + seen);
    }

    @Test
    void phoneticWordsFollowTheirInventory() {
        for (int i = 0; i < 200; i++) assertTrue(word("sounds", i).matches("[BDK][ao][nr][bdk][ao][nr]"), word("sounds", i));
    }

    @Test
    void aRepeatedTokenDrawsTwoDifferentWordsAndAPartThatNamesItselfStops() {
        String twice = ONE.compose("one", "twice", Sex.MALE, new SplittableRandom(2));
        String[] w = twice.split(" ");
        assertFalse(w[0].equals(w[1]), twice);
        assertEquals("", word("loop", 1));
    }

    @Test
    void spellingTurnsAwayWhatNoOneCouldSay() {
        Spelling s = new Spelling(List.of("damn"), 2, 14);
        assertTrue(s.ok("Brightfell"));
        assertTrue(s.ok("Varn of the Crater"));
        assertTrue(s.ok("Nine-Scars"));
        assertFalse(s.ok("Strnkvla"));
        assertFalse(s.ok("Aaaron"));
        assertFalse(s.ok("Goddamned"));
        assertFalse(s.ok("Abcdefghijklmnop"));
        assertFalse(s.ok("Ab3"));
        assertEquals("Milley", Spelling.glue("Mill", "ley"));
        assertEquals("Oriel", Spelling.collapse("Oriel"));
        assertEquals("Tobinson", Spelling.apply("%sson", "Tobin"));
        assertEquals("ap Serion", Spelling.apply("ap %s", "Serion"));
    }

    @Test
    void badDataSaysWhatWasWrong() {
        assertThrows(IllegalArgumentException.class, () -> Peoples.parse(List.of("{}"), Map.of("x", "{\"parts\": {\"a\": {\"kind\": \"nope\"}}}")));
        assertThrows(IllegalArgumentException.class, () -> Peoples.parse(List.of("{\"populations\": {\"p\": {\"cultures\": [\"ghost\"]}}}"), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> Peoples.parse(List.of("{}"), Map.of("x", "{\"parts\": {\"a\": {\"kind\": \"list\", \"corpus\": \"none\"}}}")));
    }

    @Test
    void weightsAreHonoured() {
        Weighted<String> w = Weighted.of(new java.util.LinkedHashMap<>(Map.of("a", 9.0)));
        assertEquals("a", w.pick(new SplittableRandom(1)));
        java.util.LinkedHashMap<String, Double> m = new java.util.LinkedHashMap<>();
        m.put("rare", 1.0);
        m.put("common", 9.0);
        m.put("never", 0.0);
        Weighted<String> two = Weighted.of(m);
        SplittableRandom r = new SplittableRandom(7);
        int common = 0;
        for (int i = 0; i < 1000; i++) if (two.pick(r).equals("common")) common++;
        assertTrue(common > 850 && common < 950, "common: " + common);
        assertEquals(2, two.size());
    }
}
