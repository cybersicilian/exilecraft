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

    /** Towns speak six regional tongues, not every tongue in the pack (Ian, 2026-12-18). */
    @Test
    void townsDrawTheirHomeTongueFromTheSixRegionalOnes() {
        assertEquals(List.of("fell", "fen", "gloam", "hedge", "rootsong", "tide"), TownTongue.regional(TONGUES.values()));
        for (Tongue t : TONGUES.values()) {
            if (t.towns()) assertTrue(t.speakers().isEmpty() && !t.species().isEmpty(), t.id() + " is a mob's or nobody's tongue");
        }
        List<Tongue> unmarked = TONGUES.values().stream().filter(t -> !t.towns()).toList();
        assertEquals(9, TownTongue.regional(unmarked).size(), "with none marked, every tongue");
    }

    /** A dialect is common with a loanword, never half a sentence in each tongue (2026-12-19). */
    @Test
    void aDialectLacesALineWithOneLoanwordAtMost() {
        String line = "A dull wedge splits only tempers. Slow down, there's more.";
        for (Tongue t : TONGUES.values()) {
            for (double known : new double[] {0.0, 0.3, 0.6, 0.9}) {
                List<Tongue.Span> heard = t.lace(line, known, 0, 1);
                long foreign = heard.stream().filter(s -> s.sense() != Tongue.Sense.PLAIN)
                        .mapToLong(s -> s.text().trim().split("\\s+").length).sum();
                assertTrue(foreign <= 1, t.id() + " at " + known + " laced more than one word: " + heard);
                long plainHeard = t.hear(line, known, 0).stream().filter(s -> s.sense() != Tongue.Sense.PLAIN).count();
                if (plainHeard > 0) assertEquals(1, foreign, t.id() + " at " + known + " lost its loanword: " + heard);
            }
            String whole = String.join("", t.lace(line, 0.0, 0, 0).stream().map(Tongue.Span::text).toList());
            assertEquals(line, whole, "with no loanwords the line comes through whole");
        }
    }

    @Test
    void everyTongueLoadsAndItsKinExist() {
        assertEquals(15, TONGUES.size());
        for (Tongue t : TONGUES.values()) {
            for (String k : t.kin()) assertTrue(TONGUES.containsKey(k), t.id() + " is kin to no tongue: " + k);
            // a dead tongue (Urun) has no speakers left, only the tongues that grew from it
            assertTrue(!t.speakers().isEmpty() || !t.cultures().isEmpty() || !t.kin().isEmpty(), t.id() + " is nobody's tongue");
        }
    }

    @Test
    void deepsongAndTidetongueAreMutualKinOutsideSurfaceTownPool() {
        assertTrue(TONGUES.get("deepsong").kin().contains("tide"));
        assertTrue(TONGUES.get("tide").kin().contains("deepsong"));
        assertFalse(TONGUES.get("deepsong").towns());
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
    void aLineWrittenInTheTongueKeepsItsOrderAndShowsTheWordsKnown() {
        Tongue urun = TONGUES.get("urun");
        String line = "Einhar rukut|oak piraka|plant ruk|oak hos|under, Dunla_Hosash|Sunken_Foundry sel|beside.";
        assertEquals("Einhar rukut piraka ruk hos, Dunla Hosash sel.", urun.heard(line, 0));
        assertEquals("Einhar oak plant oak under, Sunken Foundry beside.", urun.heard(line, 1));
        String some = urun.heard(line, 0.5);
        assertTrue(some.startsWith("Einhar ") && some.endsWith("."), some);
        assertEquals(urun.rank("oak") < 0.5, some.contains("oak"), "a word is known by the word of ours it stands for");
        assertEquals("Ruk", urun.heard("Ruk|oak", 0));
        assertEquals("Oak", urun.heard("Ruk|oak", 1), "a capital stays a capital");
    }

    @Test
    void aLineFileUsesTheTonguesOwnWordsInItsOwnOrder() {
        Tongue hedge = TONGUES.get("hedge");
        String line = "~|bread ~|miller ~|have nap.";   // tools/conlang/tongue_lines.py: SOV, a negative particle
        String word = hedge.word("bread");
        assertEquals(Spelling.capitalise(word) + " " + hedge.word("miller") + " " + hedge.word("have") + " nap.", hedge.heard(line, 0),
                "the coined word, the same one the line would have said aloud; a particle stays as written");
        assertEquals("Bread miller have nap.", hedge.heard(line, 1));
        assertEquals(hedge.word("oak") + "ip", hedge.heard("~ip|oak", 0).toLowerCase(java.util.Locale.ROOT), "an ending after the ~");
    }

    @Test
    @SuppressWarnings("unchecked")
    void everySpeciesButTheAdamiIsBornToATongue() throws IOException {
        Map<String, Object> file = (Map<String, Object>) com.cybersicilian.exile.rules.judge.Json.parse(Files.readString(
                Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/characters/species.json")));
        for (Object o : (List<Object>) file.get("species")) {
            Map<String, Object> sp = (Map<String, Object>) o;
            String id = (String) sp.get("id"), culture = (String) sp.get("culture");
            boolean born = TONGUES.values().stream().anyMatch(t -> t.species().contains(id) || t.cultures().contains(culture));
            assertEquals(!id.equals("human"), born, id + (born ? " should speak only the common tongue" : " is born to no tongue"));
        }
        for (Tongue t : TONGUES.values()) {
            for (String sp : t.species()) {
                assertTrue(((List<Object>) file.get("species")).stream().anyMatch(o -> sp.equals(((Map<String, Object>) o).get("id"))),
                        t.id() + " names no species " + sp);
            }
        }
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

    /** A tongue's books are written in its script (#2209, #2213): every word it coins must be in the script's letters. */
    @Test
    void aTongueWithAScriptWritesEveryWordInIt() throws IOException {
        int scripted = 0;
        for (Tongue t : TONGUES.values()) {
            if (t.script().isEmpty()) continue;
            scripted++;
            String json = Files.readString(DIR.resolve("../../scripts/" + t.script() + ".json"));
            Script s = Script.generated(json);
            java.util.Set<String> chars = new java.util.HashSet<>(List.of(" "));
            for (Object u : GeneratedScript.list(GeneratedScript.map(com.cybersicilian.exile.rules.judge.Json.parse(json), "script").get("units"), "units")) {
                chars.add(GeneratedScript.chr(GeneratedScript.map(u, "a unit").get("char")));
            }
            for (String w : LINE.split("\\W+")) {
                String spelled = s.spell(t.word(w));
                spelled.codePoints().forEach(c -> assertTrue(chars.contains(Character.toString(c)),
                        t.id() + ": " + t.word(w) + " spells " + Character.toString(c) + ", which " + t.script() + " lacks"));
            }
        }
        assertEquals(6, scripted, "the Cant, Vigil, Deepsong, Cinderspeech, Between-speech and Gloaming have letters of their own");
        assertTrue(TONGUES.get("urun").script().isEmpty(), "Urun keeps its runes");
    }

    /** Some peoples count in their own figures, some of those in our letters (Ian, 2026-12-17); the rest use ours. */
    @Test
    void someTonguesHaveTheirOwnFigures() throws IOException {
        int plain = 0;
        for (Tongue t : TONGUES.values()) {
            if (t.numerals().isEmpty()) {
                plain++;
                continue;
            }
            if (!t.script().isEmpty()) assertEquals(t.script(), t.numerals());
            Script s = Script.generated(Files.readString(DIR.resolve("../../scripts/" + t.numerals() + ".json")));
            assertTrue(s.figure(24).length() >= 2, t.id());
        }
        assertTrue(plain > 0, "not every language needs its own");
        Script eights = Script.generated(Files.readString(DIR.resolve("../../scripts/warren.json")));
        assertEquals("30", eights.figure(24), "a kobold counts in eights");
        assertTrue(Tongue.FIGURES < Tongue.COMMON, "figures come before the common words");
    }

    @Test
    void titlesAndContractionsAreWords() {
        Tongue t = TONGUES.get("umvuthi");
        assertEquals(1, t.title("Skeleton Archer", 0).size(), "no word of a thing's name is a person's");
        assertEquals(Tongue.Sense.FOREIGN, t.title("Skeleton Archer", 0).getFirst().sense());
        assertEquals(List.of(new Tongue.Span(t.word("so") + " " + t.word("i'll"), Tongue.Sense.FOREIGN)), t.hear("so I'll", 0, 0));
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
