package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1655: a seeded 300-year history yields a dozen varied questlines; every role resolves in the ledger; every
 * questline has two or more endings by different verbs; the same seed gives the same questlines; planning a world
 * takes well under a couple of seconds. Which hooks a history offers depends on it (a seed whose houses all died
 * young has few feuds), so variety is asserted per seed loosely and across seeds firmly.
 */
class StoryDirectorTest {
    private static final int YEARS = 300;
    private static final int LANDS = 40;

    private record World(StoryWorld w, long seed, long readMillis) {
    }

    private static World history(long seed) {
        RealmFixture.Setup f = RealmFixture.setup(seed, LANDS);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, x) -> all.addAll(r.events()));
        long t0 = System.nanoTime();
        StoryWorld w = new StoryWorld(end.state(), end.world(), f.config(), all);
        return new World(w, f.config().seed(), (System.nanoTime() - t0) / 1_000_000);
    }

    private static Director.Plan plan(World x) {
        return Director.plan(x.w(), Director.Config.defaults(), Choices.seeded(x.seed()));
    }

    /**
     * Seed 6 joined on 2026-12-13. Since realm diplomacy redrew every history (#1916 to #1918; the goldens were
     * printed again in #1562), none of the first five has a plot investigation planned at year 300: 7, 11, 2027 and 9
     * end with no murder plot afoot or struck unseen whose plotter lives, and 42's one is outweighed by four broken
     * pacts (an archetype holds four questlines). Of seeds 1 to 24 and 42 to 50, eight have a lead from a plot and six
     * plan it (6, 18, 22, 45, 47, 48); 6 is the lowest.
     */
    private static final long[] SEEDS = {7, 11, 2027, 9, 42, 6};
    private static final Set<Hook.Kind> PLOT_HOOKS = EnumSet.of(Hook.Kind.PLOT_AFOOT, Hook.Kind.MURDER_UNSOLVED,
            Hook.Kind.PLOT_FOUND);

    /** What a questline is about: its archetype, or for an order line the crisis it climbs to. */
    private static Archetype kind(Questline q) {
        return q.wraps().orElse(q.archetype());
    }

    @Test
    void aSeededHistoryYieldsADozenVariedQuestlines() {
        World x = history(2027);
        long t0 = System.nanoTime();
        Director.Plan p = plan(x);
        long ms = x.readMillis() + (System.nanoTime() - t0) / 1_000_000;
        System.out.println("== " + p.questlines().size() + " questlines from a " + YEARS + "-year history, planned in "
                + ms + " ms (reading the ledger and planning) ==");
        p.questlines().forEach(q -> System.out.println(Outline.render(q, x.w())));
        p.rejected().forEach(r -> System.out.println("rejected " + r));
        assertTrue(p.questlines().size() >= 12, "a dozen questlines, got " + p.questlines().size());
        assertTrue(p.rejected().isEmpty(), "none rejected: " + p.rejected());
        assertTrue(p.questlines().stream().anyMatch(q -> q.archetype() == Archetype.ORDER_LINE),
                "the strongest houses have order lines");
        assertTrue(p.questlines().stream().map(Questline::shape).distinct().count() >= 4, "varied shapes");
        assertTrue(ms < 2000, "planned in " + ms + " ms");
    }

    @Test
    void everySeedGivesADozenAndTheCatalogueFires() {
        Set<Archetype> all = EnumSet.noneOf(Archetype.class);
        int plotted = 0;
        for (long seed : SEEDS) {
            World x = history(seed);
            Director.Plan p = plan(x);
            Set<Archetype> kinds = p.questlines().stream().map(StoryDirectorTest::kind)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(Archetype.class)));
            System.out.println("seed " + seed + ": " + p.questlines().size() + " questlines, " + kinds);
            assertTrue(p.questlines().size() >= 12, "seed " + seed + ": " + p.questlines().size());
            assertTrue(kinds.size() >= 4, "seed " + seed + " varied: " + kinds);
            assertEquals(List.of(), p.rejected(), "seed " + seed);
            for (Questline q : p.questlines()) {
                assertEquals(List.of(), Checks.check(q, x.w()), q.id());
                for (Cast c : q.cast()) assertTrue(x.w().resolves(c.ref()), q.id() + " " + c);
                long verbs = q.endings().stream().map(Ending::verb).distinct().count();
                assertTrue(q.endings().size() >= 2 && verbs == q.endings().size(), q.id());
                assertTrue(q.undertakings().size() <= 7, q.id());
            }
            all.addAll(kinds);
            List<Questline> fromPlots = p.questlines().stream().filter(q -> PLOT_HOOKS.contains(q.hook().kind()))
                    .toList();
            plotted += fromPlots.size();
            fromPlots.stream().findFirst().ifPresent(q -> System.out.println(Outline.render(q, x.w())));
        }
        assertTrue(all.size() >= 8, "the catalogue fires across seeds: " + all);
        // #1697: plots (afoot, struck unseen, or found by talk, a letter or a confession) open Investigations; which
        // seeds have one live at year 300 is luck, so StoryIntriguesTest checks each road on plots laid by hand.
        assertTrue(plotted >= 1, "Investigations from plots across seeds: " + plotted);
    }

    @Test
    void checksTurnDownWhatTheLedgerCannotBack() {
        World x = history(2027);
        Questline q = plan(x).questlines().get(0);
        List<Ending> twice = List.of(q.endings().get(0), q.endings().get(0));
        Questline sameVerb = q.with(q.cast(), q.undertakings(), twice);
        assertTrue(Checks.check(sameVerb, x.w()).contains("two endings share a verb"));
        List<Cast> ghost = new ArrayList<>(q.cast());
        ghost.add(new Cast(Role.WITNESS, Ref.of(new PersonId(-5))));
        Questline invented = q.with(ghost, q.undertakings(), q.endings());
        assertTrue(Checks.check(invented, x.w()).stream().anyMatch(s -> s.startsWith("not in the ledger")));
    }

    @Test
    void theSameSeedGivesTheSameQuestlines() {
        assertEquals(plan(history(11)).questlines(), plan(history(11)).questlines());
    }
}
