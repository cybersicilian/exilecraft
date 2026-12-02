package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1729: every questline has a tenor and a mood its facts allow, a plan and a player's next ones do not repeat a story
 * while anything else is left, and a world with nothing new still gets its questline.
 */
class StoryVarietyTest {
    private static final long[] SEEDS = {7, 11, 2027, 3, 42};
    private static final int LANDS = 40;
    private static final Director.Config CFG = Director.Config.defaults();

    private record World(RealmFixture.Setup f, History.Outcome end, StoryWorld w, List<RealmEvent> told) {
    }

    private static final Map<Long, World> WORLDS = new LinkedHashMap<>();

    @BeforeAll
    static void histories() {
        for (long seed : SEEDS) {
            RealmFixture.Setup f = RealmFixture.setup(seed, LANDS);
            List<RealmEvent> all = new ArrayList<>();
            History.Outcome end = History.run(f.genesis(), f.world(), f.config(), 300, (r, x) -> all.addAll(r.events()));
            WORLDS.put(seed, new World(f, end, new StoryWorld(end.state(), end.world(), f.config(), all), all));
        }
    }

    private static Director.Plan plan(long seed) {
        return Director.plan(WORLDS.get(seed).w(), CFG, Choices.seeded(seed));
    }

    private static <K> Map<K, Long> count(List<Signature> s, Function<Signature, K> f) {
        return s.stream().collect(Collectors.groupingBy(f, Collectors.counting()));
    }

    @Test
    void everyTellingOfEveryLeadPassesTheChecksAndItsFacts() {
        int n = 0;
        for (long seed : SEEDS) {
            StoryWorld w = WORLDS.get(seed).w();
            for (Lead l : Hooks.find(w, CFG)) {
                List<String> bad = new ArrayList<>();
                List<Questline> all = Tellings.of(l, w, CFG, bad);
                assertFalse(all.isEmpty(), l.subject() + ": " + bad);
                int expected = 0;
                for (ArcShape s : l.shapes()) {
                    for (Tenor t : Tellings.tenors(l, s, w)) {
                        assertFalse(Tellings.moods(l, t).isEmpty(), l.subject() + " in " + t);
                        Questline q = Arcs.build(l, s, t, w, CFG);
                        assertEquals(List.of(), Checks.check(q, w), q.id() + " in " + t);
                        expected += Tellings.moods(l, t).size();
                        n++;
                    }
                }
                assertEquals(expected, all.size(), l.subject());
                for (Questline q : all) {
                    if (q.role(Role.FALLEN).isPresent()) assertNotEquals(Mood.FARCE, q.telling().mood(), q.id());
                    if (q.telling().tenor() == Tenor.FAITH) {
                        assertTrue(q.cast().stream().anyMatch(c -> c.ref() instanceof Ref.PersonRef p
                                && w.person(p.id()).filter(x -> x.traits().contains(TraitTag.PIOUS)).isPresent()), q.id());
                    }
                }
            }
        }
        System.out.println("tenor and shape builds checked: " + n);
    }

    @Test
    void aPlanDoesNotRepeatAStory() {
        for (long seed : SEEDS) {
            StoryWorld w = WORLDS.get(seed).w();
            Director.Plan p = plan(seed);
            List<Signature> s = p.questlines().stream().map(q -> Signature.of(q, w)).toList();
            int n = s.size();
            Set<List<Object>> ways = new HashSet<>();
            s.forEach(x -> ways.add(List.of(x.kind(), x.roads())));
            System.out.println("seed " + seed + ": " + n + " questlines, " + ways.size() + " kinds of roads, "
                    + count(s, Signature::mood) + " " + count(s, Signature::tenor) + ", repeats " + p.repeats());
            assertTrue(n >= 12, "seed " + seed + ": " + n);
            assertEquals(List.of(), p.repeats(), "seed " + seed);
            assertEquals(List.of(), p.rejected(), "seed " + seed);
            assertTrue(count(s, Signature::mood).size() >= 6, "six moods in seed " + seed);
            assertTrue(count(s, Signature::tenor).size() >= 6, "six tenors in seed " + seed);
            long cap = (n + 3) / 4;
            count(s, Signature::mood).forEach((m, c) -> assertTrue(c <= cap, "seed " + seed + " " + m + " " + c));
            count(s, Signature::tenor).forEach((t, c) -> assertTrue(c <= cap, "seed " + seed + " " + t + " " + c));
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    String both = p.questlines().get(i).id() + " and " + p.questlines().get(j).id();
                    assertFalse(s.get(i).sameTelling(s.get(j)), both + " tell the same story the same way");
                    assertFalse(s.get(i).again(s.get(j)), both + " tell the same story again");
                }
            }
            List<Questline> lines = p.questlines().stream().filter(Questline::storyline).toList();
            assertEquals(lines.size(), lines.stream().map(q -> q.telling().tenor()).distinct().count(),
                    "seed " + seed + ": each storyline leads with its own tenor");
            lines.forEach(q -> assertTrue(q.telling().moves(), q.id() + " moves from one mood to another"));
            assertEquals(p, plan(seed), "the same seed plans the same");
        }
    }

    @Test
    void tenorOpensDifferentRoads() {
        Map<Archetype, Set<Set<Verb>>> roads = new LinkedHashMap<>();
        for (World x : WORLDS.values()) {
            for (Lead l : Hooks.find(x.w(), CFG)) {
                if (l.archetype() != Archetype.SUCCESSION && l.archetype() != Archetype.RECOVERY) continue;
                for (Questline q : Tellings.of(l, x.w(), CFG, new ArrayList<>())) {
                    roads.computeIfAbsent(l.archetype(), k -> new HashSet<>()).add(Signature.of(q, x.w()).roads());
                    if (l.archetype() == Archetype.RECOVERY && !l.has(Role.RIVAL)) {
                        assertTrue(q.endings().stream().anyMatch(e -> e.key().endsWith(".return")),
                                "a lost heirloom can always be brought home: " + q.id());
                    }
                }
            }
        }
        System.out.println("roads: " + roads);
        assertTrue(roads.get(Archetype.SUCCESSION).size() >= 4, "Succession: " + roads.get(Archetype.SUCCESSION));
        assertTrue(roads.get(Archetype.RECOVERY).size() >= 4, "Recovery: " + roads.get(Archetype.RECOVERY));
    }

    @Test
    void aWorldWithNothingNewStillGetsItsQuestline() {
        StoryWorld w = WORLDS.get(2027L).w();
        Lead l = Hooks.find(w, CFG).get(0);
        List<Questline> all = Tellings.of(l, w, CFG, new ArrayList<>());
        Questline only = all.get(0);
        Variety v = new Variety(Variety.Memory.none().told(only, w), w);
        Variety.Pick p = v.pick(l, List.of(only), Choices.seeded(2027));
        assertTrue(p.repeat(), "it has been told");
        assertEquals(only, p.questline(), "but it is all there is");
        Optional<Questline> other = all.stream().filter(q -> !Signature.of(q, w).again(Signature.of(only, w))).findFirst();
        if (other.isPresent()) {
            Variety.Pick q = v.pick(l, all, Choices.seeded(2027));
            assertFalse(q.repeat(), "another telling is left");
            assertFalse(Signature.of(q.questline(), w).sameTelling(Signature.of(only, w)));
        }
    }

    @Test
    void whatAPlayerHasHeardIsNotToldAgain() {
        for (long seed : SEEDS) {
            World x = WORLDS.get(seed);
            Variety.Memory m = Variety.Memory.none();
            List<Signature> heard = new ArrayList<>();
            List<RealmEvent> told = new ArrayList<>(x.told());
            History.Outcome now = x.end();
            int near = 0;
            for (int year = 0; year < 10; year++) {
                StoryWorld w = new StoryWorld(now.state(), now.world(), x.f().config(), told);
                Director.Plan p = Director.planFor(w, CFG, Choices.seeded(seed), List.of(), m);
                for (int k = 0; k < 2; k++) {
                    Optional<Questline> next = Variety.offer(p.questlines(), m, w);
                    if (next.isEmpty()) break;
                    Signature s = Signature.of(next.get(), w);
                    List<Signature> recent = heard.subList(Math.max(0, heard.size() - 12), heard.size());
                    assertFalse(recent.contains(s), "seed " + seed + " year " + year + " tells " + s + " again");
                    if (recent.stream().anyMatch(s::sameTelling)) near++;
                    heard.add(s);
                    m = m.told(next.get(), w);
                }
                now = History.run(now.state(), now.world(), x.f().config(), 1, (r, t) -> told.addAll(r.events()));
            }
            long moods = heard.stream().map(Signature::mood).distinct().count();
            int same = 0;
            for (int i = 1; i < heard.size(); i++) if (heard.get(i).tenor() == heard.get(i - 1).tenor()) same++;
            System.out.println("seed " + seed + ": " + heard.size() + " offered in ten years, " + moods + " moods, "
                    + same + " tenors twice running, " + near + " the same telling within twelve");
            assertTrue(heard.size() >= 12, "seed " + seed + " offered " + heard.size());
            assertTrue(moods >= 6, "seed " + seed + " moods " + moods);
        }
    }

    @Test
    void theMemoryKeepsTheLastFew() {
        StoryWorld w = WORLDS.get(7L).w();
        Questline q = plan(7).questlines().get(0);
        Variety.Memory m = Variety.Memory.none();
        for (int i = 0; i < 60; i++) m = m.told(q, w);
        assertEquals(Variety.Memory.CHARACTER, m.character().size());
        assertEquals(Variety.Memory.WORLD, m.world().size());
    }
}
