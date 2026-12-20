package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.JudgeService;
import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.story.facts.FactText;
import com.cybersicilian.exile.rules.story.facts.Fleshing;
import com.cybersicilian.exile.rules.story.facts.Fleshing.Fleshed;
import com.cybersicilian.exile.rules.story.facts.LedgerNames;
import com.cybersicilian.exile.rules.story.facts.Picks;
import com.cybersicilian.exile.rules.story.facts.Said;
import com.cybersicilian.exile.rules.story.facts.StoryFact;
import com.cybersicilian.exile.rules.story.facts.StoryFact.InnerLife;
import com.cybersicilian.exile.rules.story.facts.StoryFact.MinorFigure;
import com.cybersicilian.exile.rules.story.facts.StoryFact.SiteStory;
import com.cybersicilian.exile.rules.story.facts.Wording;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1658: fleshing out the world. Over seeded 300-year histories, every story fact cites events the history told, every
 * name in it is a slot the ledger fills, minor figures are named by Peoples, the same seed gives the same facts, a
 * writer's sentence that names anyone itself is turned down for the template, and Jev's picks stay inside the lists.
 */
class StoryFactsTest {
    private static final long[] SEEDS = {1, 2, 3};
    private static final Path NAMING = Path.of("../../mods/exile-core/src/main/resources/data/exile_core/exile/naming");
    private static final String[] SEASONS = {"spring", "summer", "autumn", "winter"};

    private static Peoples peoples() {
        assertTrue(Files.isDirectory(NAMING), "the Peoples data: " + NAMING.toAbsolutePath());
        return Peoples.load(NAMING);
    }

    /** The fixture's peoples have no naming data of their own, so each borrows one of Peoples' cultures; in play each
     * realm people names its own ({@code People.naming}). */
    private static Fleshing.Namer namer(Peoples p) {
        List<String> cultures = p.cultures().keySet().stream().sorted().toList();
        return (people, sex, seed) -> p.person(cultures.get(Math.floorMod(people.v().hashCode(), cultures.size())), sex,
                new SplittableRandom(seed));
    }

    private static Fleshed flesh(long seed, Picks picks, Fleshing.Writer writer) {
        return Fleshing.run(StorySitesTest.world(seed), seed, picks, namer(peoples()), writer);
    }

    private static List<Said> readings(StoryFact f) {
        List<Said> out = new ArrayList<>(List.of(f.said(), FactText.archive(f), FactText.rumour(f)));
        if (f instanceof InnerLife x) out.add(FactText.talk(x));
        if (f instanceof SiteStory s) FactText.page(s).ifPresent(out::add);
        return out;
    }

    @Test
    void everyFactCitesTheHistoryAndNamesOnlyThroughSlots() {
        Peoples peoples = peoples();
        int[] kinds = new int[5];
        for (long seed : SEEDS) {
            StoryWorld w = StorySitesTest.world(seed);
            long t0 = System.nanoTime();
            Fleshed f = Fleshing.run(w, seed, Picks.seeded(seed), namer(peoples), Fleshing.Writer.NONE);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            assertTrue(ms < 5_000, "fleshing a world takes " + ms + " ms");
            assertEquals(List.of(), f.rejected());
            kinds[0] += f.figures().size();
            kinds[1] += f.sites().size();
            kinds[2] += (int) f.sites().stream().filter(s -> s.page().isPresent()).count();
            kinds[3] += f.minor().size();
            kinds[4] += f.artifacts().size();
            for (StoryFact x : f.all()) {
                assertFalse(x.cites().isEmpty(), x.id() + " cites nothing");
                for (long id : x.cites()) assertTrue(w.event(id).isPresent(), x.id() + " cites event " + id + ", not in the history");
                assertTrue(w.resolves(x.subject()), x.id() + " is about " + x.subject());
                for (Said s : readings(x)) {
                    assertEquals(StoryFact.Source.DIRECTOR, s.source());
                    assertEquals(List.of(), Wording.problems(s.text(), s.slots().keySet()), x.id() + ": " + s.text());
                    for (Said.Slot slot : s.slots().values()) {
                        if (slot instanceof Said.Slot.Of o) assertTrue(w.resolves(o.ref()), x.id() + " names " + o.ref());
                    }
                }
            }
            for (MinorFigure m : f.minor()) {
                assertFalse(m.name().isBlank() || m.name().equals(Peoples.NAMELESS), "named by Peoples: " + m);
                assertFalse(m.said().text().contains(m.name()), "the name is a slot, not text: " + m.said().text());
            }
            if (seed == SEEDS[0]) print(f, new LedgerNames(w, peoples, seed, -300,
                    t -> "the " + SEASONS[Math.floorMod(t, 4)] + " of year " + t / StoryWorld.TURNS_A_YEAR));
        }
        System.out.printf("%d inner lives, %d site stories (%d last pages), %d minor figures, %d heirloom epithets%n",
                kinds[0], kinds[1], kinds[2], kinds[3], kinds[4]);
        for (int k : kinds) assertTrue(k > 0, "every kind of fact appears: " + java.util.Arrays.toString(kinds));
    }

    private static void print(Fleshed f, LedgerNames n) {
        f.figures().stream().limit(4).forEach(x -> {
            System.out.println("ARCHIVE " + FactText.fill(FactText.archive(x), n));
            System.out.println("  TALK  " + FactText.fill(FactText.talk(x), n));
            System.out.println("  RUMOUR " + FactText.fill(FactText.rumour(x), n));
        });
        f.sites().stream().filter(s -> s.page().isPresent()).limit(3).forEach(x -> {
            System.out.println("SITE " + FactText.fill(x.said(), n));
            System.out.println("  PAGE " + FactText.fill(x.page().get().said(), n));
        });
        f.minor().stream().limit(3).forEach(x -> System.out.println("MINOR " + FactText.fill(x.said(), n)));
        f.artifacts().stream().limit(3).forEach(x -> System.out.println("HEIRLOOM " + FactText.fill(x.said(), n)));
    }

    @Test
    void theSameSeedGivesTheSameFactsAndTheyKeep() {
        Fleshed a = flesh(2, Picks.seeded(2), Fleshing.Writer.NONE);
        assertEquals(a, flesh(2, Picks.seeded(2), Fleshing.Writer.NONE));
        Object back = Tree.decode(Json.parse(Json.write(Tree.encode(a))), Fleshed.class);
        assertEquals(a, back, "saved with the world and read back");
    }

    @Test
    void plannedFactsCanBeWrittenAfterPlanning() {
        long seed = 1;
        StoryWorld world = StorySitesTest.world(seed);
        Fleshing.Namer namer = namer(peoples());
        Fleshing.Writer writer = f -> Optional.of(f.said().text());
        Fleshed planned = Fleshing.plan(world, seed, Picks.seeded(seed), namer);
        assertEquals(Fleshing.run(world, seed, Picks.seeded(seed), namer, writer),
                Fleshing.writePlanned(planned, writer));
    }

    @Test
    void aWriterThatNamesAnyoneIsTurnedDown() {
        Fleshing.Writer inventive = f -> Optional.of(f instanceof InnerLife ? "{who} longs for the hall of Morwen Ashby." : "Since 212 nobody came.");
        Fleshed plain = flesh(1, Picks.seeded(1), Fleshing.Writer.NONE);
        Fleshed tried = flesh(1, Picks.seeded(1), inventive);
        assertEquals(plain.all(), tried.all(), "every piece keeps its template");
        assertEquals(plain.all().size(), tried.rejected().size());
        assertTrue(tried.rejected().get(0).contains("a name of its own: Morwen"), tried.rejected().get(0));

        Fleshed kept = flesh(1, Picks.seeded(1), f -> f instanceof InnerLife ? Optional.of("{who} broods by the fire at night.") : Optional.empty());
        assertEquals(List.of(), kept.rejected());
        assertTrue(kept.figures().stream().allMatch(x -> x.said().source() == StoryFact.Source.WRITER
                && x.said().text().equals("{who} broods by the fire at night.")));
    }

    @Test
    void jevPicksFromTheListAndAnythingElseFallsBack() {
        List<Map<String, java.util.Set<String>>> asked = new ArrayList<>();
        JudgeService last = (q, s, schema) -> {
            asked.add(schema);
            Map<String, String> a = new java.util.HashMap<>();
            schema.forEach((k, v) -> a.put(k, new ArrayList<>(v).get(v.size() - 1)));
            return CompletableFuture.completedFuture(Optional.of(a));
        };
        Fleshed judged = flesh(3, Picks.judged(last, Picks.seeded(3), 10_000, Duration.ofSeconds(1)), Fleshing.Writer.NONE);
        List<InnerLife> figures = judged.figures();
        assertEquals(figures.size() + judged.artifacts().size(), asked.size(), "one question per subject");
        for (int i = 0; i < figures.size(); i++) {
            List<String> wants = new ArrayList<>(asked.get(i).get("want"));
            assertTrue(wants.get(wants.size() - 1).startsWith(figures.get(i).want().value().name()),
                    "Jev's want is kept: " + wants + " -> " + figures.get(i).want());
        }
        Fleshed seeded = flesh(3, Picks.seeded(3), Fleshing.Writer.NONE);
        assertNotEquals(seeded.figures(), figures, "Jev's picks show");

        JudgeService wild = (q, s, schema) -> CompletableFuture.completedFuture(Optional.of(Map.of("want", "TO_RULE_THE_SEA")));
        assertEquals(seeded, flesh(3, Picks.judged(wild, Picks.seeded(3), 10_000, Duration.ofSeconds(1)), Fleshing.Writer.NONE));
        assertEquals(seeded, flesh(3, Picks.judged(wild, Picks.seeded(3), 0, Duration.ofSeconds(1)), Fleshing.Writer.NONE),
                "past its budget the seeded picks stand");
    }
}
