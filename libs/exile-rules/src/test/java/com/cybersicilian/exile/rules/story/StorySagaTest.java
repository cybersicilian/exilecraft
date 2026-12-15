package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1664: three seeds give three different sagas, printed, each with beats bound to ledger facts (events the history
 * told) in at least three act bands, in band order; the same history gives the same saga.
 */
class StorySagaTest {
    private static final long[] SEEDS = {7, 11, 2027};

    private static StoryWorld history(long seed) {
        RealmFixture.Setup f = RealmFixture.setup(seed, 40);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), 300, (r, x) -> all.addAll(r.events()));
        return new StoryWorld(end.state(), end.world(), f.config(), all);
    }

    @Test
    void threeSeedsThreeSagasAcrossTheActs() {
        Director.Config cfg = Director.Config.defaults();
        Set<String> told = new HashSet<>();
        for (long seed : SEEDS) {
            StoryWorld w = history(seed);
            Saga s = Saga.of(w, cfg).orElseThrow(() -> new AssertionError("seed " + seed + " has no saga"));
            assertEquals(s, Saga.of(w, cfg).orElseThrow(), "the same history, the same saga");
            System.out.println("seed " + seed + ": " + s.key() + " on " + s.lead().subject() + " ("
                    + s.lead().hook().kind() + ", weight " + s.lead().weight() + ")");
            Set<ActBand> bands = new HashSet<>();
            int last = -1;
            for (Saga.Beat b : s.beats()) {
                RealmEvent e = w.event(b.fact().event()).orElseThrow(() -> new AssertionError("cites no event"));
                assertTrue(w.resolves(b.about()), b.key() + " is about something in the ledger");
                assertTrue(b.band().low() > last, "beats run in band order");
                last = b.band().low();
                bands.add(b.band());
                System.out.println("  acts " + b.band().low() + "-" + b.band().high() + " " + b.key() + ": "
                        + e.getClass().getSimpleName() + " in turn " + e.turn() + ", about " + b.about());
            }
            assertTrue(bands.size() >= 3, "seed " + seed + " threads " + bands.size() + " act bands");
            told.add(s.kind() + ":" + s.lead().subject() + ":" + s.beats().stream().map(b -> b.fact().event()).toList());
        }
        assertEquals(SEEDS.length, told.size(), "every seed its own saga: " + told);
    }

    /** #1732 V5: with the saga leading (the game's tuning) no more order lines lead with its tenor than without. */
    @Test
    void theSagasTenorIsKeptFromTheOrderLines() {
        assertFalse(Director.Config.defaults().sagaLeads(), "the golden plans were printed without it");
        assertTrue(Director.Config.inPlay().sagaLeads());
        for (long seed : SEEDS) {
            StoryWorld w = history(seed);
            Saga s = Saga.of(w, Director.Config.defaults()).orElseThrow();
            Tenor t = s.tenor(w).orElseThrow(() -> new AssertionError("seed " + seed + ": a saga with no tenor"));
            long without = led(w, Director.Config.defaults(), seed, t);
            long with = led(w, Director.Config.inPlay(), seed, t);
            System.out.println("seed " + seed + ": the saga leads with " + t + "; order lines in it " + without
                    + " without, " + with + " with");
            assertTrue(with <= without, "seed " + seed + ": the saga leading never adds an order line in its tenor");
        }
    }

    private static long led(StoryWorld w, Director.Config cfg, long seed, Tenor t) {
        return Director.plan(w, cfg, Choices.seeded(seed)).questlines().stream()
                .filter(q -> q.archetype() == Archetype.ORDER_LINE && q.telling().tenor() == t).count();
    }
}
