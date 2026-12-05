package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.story.Adapted.Closure;
import com.cybersicilian.exile.rules.story.Adapted.Fate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1695: stories adapt when the cast dies. Questlines planned at the end of a 300-year history are read again after
 * the realm has run on (people die, wars end, heirlooms move): each stands, is recast with the checks passing, or
 * closes for a reason. A patron killed outright passes the ask to kin; a figure's death ends their arc.
 */
class StoryAdaptTest {
    private static final long[] SEEDS = {7, 11, 2027, 3, 42};
    private static final int YEARS = 300;
    private static final int LATER = 15;
    private static final int LANDS = 40;

    private record Run(StoryWorld then, StoryWorld now, List<Questline> open) {
    }

    private static Run run(long seed) {
        RealmFixture.Setup f = RealmFixture.setup(seed, LANDS);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, x) -> all.addAll(r.events()));
        StoryWorld then = new StoryWorld(end.state(), end.world(), f.config(), all);
        List<Questline> open = Director.plan(then, Director.Config.defaults(), Choices.seeded(seed)).questlines();
        History.Outcome later = History.run(end.state(), end.world(), f.config(), LATER,
                (r, x) -> all.addAll(r.events()));
        return new Run(then, new StoryWorld(later.state(), later.world(), f.config(), all), open);
    }

    @Test
    void afterFifteenYearsEveryQuestlineStandsRecastsOrCloses() {
        Map<Fate, Integer> fates = new EnumMap<>(Fate.class);
        Map<Closure, Integer> why = new EnumMap<>(Closure.class);
        for (long seed : SEEDS) {
            Run r = run(seed);
            List<Adapted> out = Director.adapt(r.open(), r.now());
            assertEquals(r.open().size(), out.size());
            Map<Fate, Integer> mine = new EnumMap<>(Fate.class);
            for (Adapted a : out) {
                mine.merge(a.fate(), 1, Integer::sum);
                if (a.fate() == Fate.CLOSED) {
                    assertTrue(a.closure().isPresent(), a.questline().id());
                    why.merge(a.closure().get(), 1, Integer::sum);
                    continue;
                }
                assertTrue(Checks.check(a.questline(), r.now()).isEmpty(),
                        a.questline().id() + ": " + Checks.check(a.questline(), r.now()));
                assertTrue(a.questline().role(Role.PATRON).map(r.now()::alive).orElse(false), a.questline().id());
                if (a.fate() == Fate.RECAST) {
                    assertFalse(a.recast().isEmpty() && a.dropped().isEmpty(), a.questline().id());
                    a.recast().forEach(x -> System.out.println("seed " + seed + " " + a.questline().id() + ": "
                            + x.role() + " " + Outline.name(x.from(), r.now()) + " -> "
                            + Outline.name(x.to(), r.now())));
                }
            }
            mine.forEach((k, v) -> fates.merge(k, v, Integer::sum));
            System.out.println("seed " + seed + " after " + LATER + " years: " + mine);
        }
        System.out.println("closed: " + why);
        assertTrue(fates.getOrDefault(Fate.RECAST, 0) >= 1, "nothing recast: " + fates);
        assertTrue(fates.getOrDefault(Fate.CLOSED, 0) >= 1, "nothing closed: " + fates);
        assertTrue(fates.getOrDefault(Fate.STANDS, 0) >= 1, "nothing stood: " + fates);
    }

    @Test
    void aSlainPatronsAskPassesToKin() {
        int passed = 0;
        for (long seed : SEEDS) {
            Run r = run(seed);
            for (Questline q : r.open()) {
                PersonId patron = ((Ref.PersonRef) q.role(Role.PATRON).orElseThrow()).id();
                StoryWorld w = kill(r.then(), patron);
                Adapted a = Adapt.adapt(q, w);
                assertNotEquals(Fate.STANDS, a.fate(), q.id());
                if (a.fate() != Fate.RECAST) continue;
                Ref heir = a.questline().role(Role.PATRON).orElseThrow();
                assertNotEquals(Ref.of(patron), heir);
                assertTrue(w.alive(heir));
                assertTrue(a.recast().stream().anyMatch(x -> x.role() == Role.PATRON && x.to().equals(heir)));
                assertTrue(Checks.check(a.questline(), w).isEmpty());
                passed++;
            }
        }
        System.out.println("asks passed to kin when the patron was slain: " + passed);
        assertTrue(passed >= 5, "too few asks passed on: " + passed);
    }

    @Test
    void aFiguresArcEndsWithThem() {
        int ended = 0;
        for (long seed : SEEDS) {
            Run r = run(seed);
            for (Questline q : r.open()) {
                Optional<Ref> figure = q.role(Role.FIGURE).filter(x -> x instanceof Ref.PersonRef);
                if (figure.isEmpty() || !r.then().alive(figure.get())) continue;
                Adapted a = Adapt.adapt(q, kill(r.then(), ((Ref.PersonRef) figure.get()).id()));
                assertEquals(Fate.CLOSED, a.fate(), q.id());
                ended++;
            }
        }
        assertTrue(ended >= 1, "no figure arc to end");
    }

    @Test
    void theSameWorldAdaptsTheSameWay() {
        Run r = run(11);
        assertEquals(Director.adapt(r.open(), r.now()), Director.adapt(r.open(), r.now()));
    }

    /** The same world with one more person dead this turn. */
    private static StoryWorld kill(StoryWorld w, PersonId id) {
        RealmState s = w.s;
        List<Person> people = s.people().stream().map(p -> p.id().equals(id) ? p.died(s.turn()) : p).toList();
        RealmState t = new RealmState(s.version(), s.turn(), s.nextId(), s.holdings(), s.houses(), people,
                s.lineages(), s.claims(), s.grudges(), s.wars(), s.pacts(), s.pending(), s.artifacts(), s.sites(),
                s.beasts(), s.plots(), s.deJure());
        return new StoryWorld(t, w.w, w.c, w.history());
    }
}
