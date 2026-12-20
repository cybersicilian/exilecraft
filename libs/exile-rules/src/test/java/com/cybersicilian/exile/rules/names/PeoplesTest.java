package com.cybersicilian.exile.rules.names;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The shipped peoples (Exile Core's data/exile_core/exile/naming) and what they promise: many names, all sayable. */
class PeoplesTest {
    static final Path DIR = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/naming");
    static final Peoples PEOPLES = Peoples.load(DIR);

    @Test
    void everyCultureAndPopulationLoads() {
        assertEquals(Set.of("settler", "starwatch", "artificer", "hollowed", "adherent", "holdfolk"),
                PEOPLES.cultures().keySet());
        assertTrue(PEOPLES.populations().keySet().containsAll(List.of("townsfolk", "merchants", "survivors", "order", "raiders",
                "adherents")));
        for (Culture c : PEOPLES.cultures().values()) {
            assertTrue(c.has("given"), c.id() + " has no given names");
            assertTrue(c.has("family"), c.id() + " has no family names");
            assertTrue(c.has("place"), c.id() + " has no places");
        }
    }

    /** Racial, syllabic, phonetic and other: every culture's given names mix a list, syllables, phonemes and a chain. */
    @Test
    void everyCultureMixesEveryKindOfGenerator() {
        for (Culture c : PEOPLES.cultures().values()) {
            Set<String> kinds = new HashSet<>();
            c.parts().forEach((name, g) -> { if (name.startsWith("given")) kinds(g, kinds); });
            assertTrue(kinds.containsAll(Set.of("list", "syllabic", "phonetic", "markov")), c.id() + " given: " + kinds);
            Set<String> family = new HashSet<>();
            kinds(c.parts().get("family"), family);
            assertTrue(c.id().equals("hollowed") || family.size() >= 3, c.id() + " family: " + family);
        }
    }

    /** A town's newcomers follow its ring's voice (#1542): Settlers in the Wake, the old orders out in the outlands. */
    @Test
    void townsfolkHeritageFollowsTheRing() {
        assertEquals("townsfolk_wake", PEOPLES.local("townsfolk", "wake"));
        assertEquals("townsfolk_outlands", PEOPLES.local("townsfolk", "outlands"));
        assertEquals("townsfolk", PEOPLES.local("townsfolk", "beyond"));
        assertEquals("townsfolk", PEOPLES.local("townsfolk", null));
        assertEquals("merchants", PEOPLES.local("merchants", "wake"));
        double settlers = 1, previous = 1;
        for (String ring : List.of("wake", "settling", "frontier", "hardlands", "outlands")) {
            settlers = settlerShare(PEOPLES.local("townsfolk", ring));
            assertTrue(settlers <= previous, ring + " has more Settlers than the ring inside it: " + settlers);
            previous = settlers;
        }
        assertTrue(settlerShare("townsfolk_wake") > 0.8, "Wake towns are Settler towns");
        assertTrue(settlerShare("townsfolk_outlands") < 0.3, "outlands towns are mostly Starwatch and Artificer");
    }

    private static double settlerShare(String population) {
        SplittableRandom r = new SplittableRandom(1542);
        int n = 4_000, settlers = 0;
        for (int i = 0; i < n; i++) {
            if (PEOPLES.heritage(population, r).orElseThrow().own().id().equals("settler")) settlers++;
        }
        return settlers / (double) n;
    }

    @Test
    void townsfolkNamesAreAlmostNeverRepeated() {
        SplittableRandom r = new SplittableRandom(2027);
        Set<String> names = new HashSet<>(), given = new HashSet<>(), family = new HashSet<>();
        int n = 10_000;
        for (int i = 0; i < n; i++) {
            String name = PEOPLES.person("townsfolk", Sex.of(r.nextBoolean()), r);
            names.add(name);
            given.add(name.substring(0, name.indexOf(' ')));
            family.add(name.substring(name.lastIndexOf(' ') + 1));
        }
        assertTrue(names.size() > n * 0.97, "distinct names: " + names.size());
        assertTrue(given.size() > 2_500, "distinct given names: " + given.size());
        assertTrue(family.size() > 3_000, "distinct family names: " + family.size());
    }

    @Test
    void everyCulturesPartsAreWide() {
        for (Culture c : PEOPLES.cultures().values()) {
            for (String part : List.of("given", "family", "place")) {
                SplittableRandom r = new SplittableRandom(c.id().hashCode());
                Set<String> seen = new HashSet<>();
                for (int i = 0; i < 2_000; i++) seen.add(PEOPLES.word(c.id(), part, r));
                assertTrue(seen.size() > 300, c.id() + " " + part + ": " + seen.size() + " distinct of 2000");
            }
        }
    }

    @Test
    void everyNameReadsAsANameAndStartsWithTheGivenName() {
        Pattern clean = Pattern.compile("[A-Z][A-Za-z'-]*( [A-Za-z'-]+)*");
        for (String pop : PEOPLES.populations().keySet()) {
            SplittableRandom r = new SplittableRandom(pop.hashCode());
            for (int i = 0; i < 3_000; i++) {
                String name = PEOPLES.person(pop, Sex.of(r.nextBoolean()), r);
                assertTrue(clean.matcher(name).matches(), pop + ": '" + name + "'");
                assertFalse(name.matches("(?i).*\\bthe the\\b.*") || name.contains("  "), name);
                assertTrue(name.length() <= 40, name);
            }
        }
        for (Culture c : PEOPLES.cultures().values()) {
            c.forms().values().forEach(w -> w.items().forEach(f -> assertTrue(f.startsWith("{given}"), c.id() + ": " + f)));
        }
    }

    @Test
    void theSameSeedGivesTheSameNames() {
        for (int seed = 0; seed < 20; seed++) {
            assertEquals(PEOPLES.person("townsfolk", Sex.FEMALE, new SplittableRandom(seed)),
                    PEOPLES.person("townsfolk", Sex.FEMALE, new SplittableRandom(seed)));
        }
    }

    @Test
    void someTownsfolkCarryTwoHeritages() {
        SplittableRandom r = new SplittableRandom(5);
        int mixed = 0, other = 0;
        for (int i = 0; i < 2_000; i++) {
            Peoples.Heritage h = PEOPLES.heritage("townsfolk", r).orElseThrow();
            if (h.mixed()) mixed++;
            if (!h.own().id().equals("settler")) other++;
        }
        assertTrue(mixed > 100 && mixed < 600, "mixed: " + mixed);
        assertTrue(other > 300 && other < 900, "not settler: " + other);
    }

    @Test
    void fixedWordsStandInForParts() {
        Peoples.Heritage settler = new Peoples.Heritage(PEOPLES.culture("settler").orElseThrow(), PEOPLES.culture("settler").orElseThrow());
        SplittableRandom r = new SplittableRandom(3);
        for (int i = 0; i < 300; i++) {
            String name = PEOPLES.person(settler, Sex.MALE, r, Map.of("family", "Fenn", "place", "Ashford"));
            assertTrue(name.endsWith(" Fenn") || name.endsWith(" of Ashford") || name.endsWith("Fenn-Fenn"), name);
        }
    }

    /** The family name is what the form's family tokens drew, read from the custom (#2516), never from the shape. */
    @Test
    void aNamedPersonSaysWhichWordsAreTheFamilyName() {
        Peoples.Heritage starwatch = new Peoples.Heritage(PEOPLES.culture("starwatch").orElseThrow(),
                PEOPLES.culture("starwatch").orElseThrow());
        SplittableRandom r = new SplittableRandom(11);
        int twoGiven = 0, withFamily = 0;
        for (int i = 0; i < 600; i++) {
            Peoples.Named n = PEOPLES.named(starwatch, Sex.FEMALE, r, Map.of());
            if (n.hasFamily()) {
                withFamily++;
                assertTrue(n.name().endsWith(" " + n.family()), n.toString());
            } else if (!n.name().contains(" of ")) {
                twoGiven++;
                assertEquals(2, n.name().split(" ").length, "a '{given} {given}' name looks like given and family: " + n);
            }
        }
        assertTrue(twoGiven > 0 && withFamily > 0, twoGiven + " two-given, " + withFamily + " with family");

        Peoples.Heritage settler = new Peoples.Heritage(PEOPLES.culture("settler").orElseThrow(), PEOPLES.culture("settler").orElseThrow());
        for (int i = 0; i < 600; i++) {
            Peoples.Named n = PEOPLES.named(settler, Sex.MALE, r, Map.of("family", "Fenn"));
            if (n.hasFamily()) {
                assertEquals("Fenn", n.family());
                assertTrue(n.name().endsWith(" Fenn") && !n.name().contains("Fenn-Fenn"), n.toString());
            } else {
                assertTrue(n.name().contains(" of "), n.toString());
            }
        }
        assertEquals(Peoples.Named.NAMELESS, Peoples.EMPTY.named("townsfolk", Sex.ANY, r, Map.of()));
    }

    @Test
    void raidChiefsAreHollowed() {
        SplittableRandom r = new SplittableRandom(9);
        Set<String> chiefs = new HashSet<>();
        for (int i = 0; i < 1_000; i++) chiefs.add(PEOPLES.person("raiders", Sex.MALE, r));
        assertTrue(chiefs.size() > 900, "distinct chiefs: " + chiefs.size());
        assertTrue(chiefs.stream().anyMatch(c -> c.contains(" the ")));
    }

    @Test
    void nothingLoadedIsNameless() {
        assertEquals(Peoples.NAMELESS, Peoples.EMPTY.person("townsfolk", Sex.ANY, new SplittableRandom(1)));
        assertEquals("", Peoples.EMPTY.word("settler", "given", new SplittableRandom(1)));
    }

    @Test
    void dataFilesAreAllRead() throws Exception {
        try (var files = Files.list(DIR.resolve("cultures"))) {
            assertEquals(files.count(), PEOPLES.cultures().size());
        }
    }

    static void kinds(NameGen g, Set<String> out) {
        switch (g) {
            case NameGen.Pick p -> out.add("list");
            case NameGen.Slots s -> out.add("syllabic");
            case NameGen.Derive d -> out.add("derived");
            case NameGen.Mix m -> m.of().items().forEach(x -> kinds(x, out));
            case Phonetic p -> out.add("phonetic");
            case Markov k -> out.add("markov");
        }
    }
}
