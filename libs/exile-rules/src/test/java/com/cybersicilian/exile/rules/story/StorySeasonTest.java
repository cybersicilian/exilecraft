package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.RealmFixture;
import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.TurnResult;
import com.cybersicilian.exile.rules.realm.WorldTurn;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.PlayerDeed;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1662: the director's seasonal pass. Over a seeded run of seasons it opens at most two questlines a realm and one
 * for each party near it, opens nothing where no party is, keeps a realm quiet the season after a loud one, and gives
 * the same developments for the same snapshot. A slain figure's deed reaches the next turn as a death.
 */
class StorySeasonTest {
    private static final int SEASONS = 4;

    private record Start(RealmState s, WorldView w, TurnConfig c, List<RealmEvent> all) {
    }

    private static Start history(long seed) {
        RealmFixture.Setup f = RealmFixture.setup(seed, 40);
        List<RealmEvent> all = new ArrayList<>();
        History.Outcome end = History.run(f.genesis(), f.world(), f.config(), 200, (r, x) -> all.addAll(r.events()));
        return new Start(end.state(), end.world(), f.config(), all);
    }

    /** One party near every other realm, two near the first: some realms have none. */
    private static Map<Integer, Integer> parties(StoryWorld w) {
        Map<Integer, Integer> out = new HashMap<>();
        List<Holding> tops = w.ix.tops();
        for (int i = 0; i < tops.size(); i += 2) out.put(tops.get(i).id().v(), i == 0 ? 2 : 1);
        return out;
    }

    @Test
    void aSeasonedRunStaysInsideItsBudget() {
        Start x = history(7);
        RealmState s = x.s();
        WorldView w = x.w();
        List<RealmEvent> all = new ArrayList<>(x.all());
        List<Questline> open = List.of();
        SeasonPass.Memory memory = SeasonPass.Memory.none();
        SeasonPass.Config cfg = SeasonPass.Config.defaults();
        int opened = 0;
        for (int season = 0; season < SEASONS; season++) {
            TurnResult t = WorldTurn.run(s, w, x.c());
            s = t.next();
            all.addAll(t.events());
            w = w.withTowns(w.towns(), w.ties());
            StoryWorld now = new StoryWorld(s, w, x.c(), all);
            Director.Plan plan = Director.plan(now, Director.Config.defaults(), Choices.seeded(x.c().seed()));
            Map<Integer, Integer> parties = parties(now);
            SeasonPass.Result r = SeasonPass.run(now, open, plan, parties, memory, cfg);
            assertEquals(r, SeasonPass.run(now, open, plan, parties, memory, cfg), "the same snapshot, the same pass");
            Map<Integer, Integer> per = new HashMap<>();
            for (Questline q : r.opened()) {
                int realm = SeasonPass.realm(now, q);
                per.merge(realm, 1, Integer::sum);
                assertTrue(!SeasonPass.loud(q) || !memory.loud().contains(realm), "a quiet season after a loud one");
            }
            for (Map.Entry<Integer, Integer> e : per.entrySet()) {
                int cap = Math.min(cfg.perRealm(), parties.getOrDefault(e.getKey(), 0) * cfg.perParty());
                assertTrue(e.getValue() <= cap, "realm " + e.getKey() + " opened " + e.getValue() + " of " + cap);
            }
            System.out.println("season " + season + ": opened " + r.opened().size() + ", closed " + r.closed().size()
                    + ", open " + r.open().size() + ", loud " + r.next().loud());
            opened += r.opened().size();
            open = r.open();
            memory = r.next();
        }
        assertTrue(opened > 0, "the passes opened something");
    }

    @Test
    void proofAndBackingGiveOneDegreeOfSupportToTheSameClaim() {
        RealmFixture.Setup f = RealmFixture.setup(7, 40);
        StoryWorld w = new StoryWorld(f.genesis(), f.world(), f.config(), List.of());
        Ref.HouseRef house = Ref.of(w.s.houses().get(0).id());
        Ref.HoldingRef title = Ref.of(w.s.holdings().get(0).id());
        Deed proof = Deed.of(Deed.Kind.CLAIM_PROVEN, house, title);
        Deed backing = Deed.of(Deed.Kind.CLAIM_BACKED, house, title);
        List<PlayerDeed> expected = List.of(new PlayerDeed(PlayerDeed.Kind.BACKED, house.v(), title.v()));
        assertEquals(expected, WorldDeeds.of(List.of(proof), w, Optional.empty()));
        assertEquals(expected, WorldDeeds.of(List.of(backing, proof, proof), w, Optional.empty()));
        assertEquals(List.of(), WorldDeeds.of(List.of(
                Deed.of(Deed.Kind.CLAIM_PRESSED, house, title), Deed.of(Deed.Kind.CLAIM_RENOUNCED, house, title),
                Deed.of(Deed.Kind.CLAIM_PROVEN, house), Deed.of(Deed.Kind.CLAIM_PROVEN, title, house)),
                w, Optional.empty()));
    }

    @Test
    void aSlainFigureReachesTheNextTurnAsADeath() {
        Start x = history(7);
        StoryWorld w = new StoryWorld(x.s(), x.w(), x.c(), x.all());
        Optional<Ref.PersonRef> ruler = w.ix.tops().stream().map(h -> h.holder()).flatMap(Optional::stream)
                .filter(p -> !w.ix.seated(p)).map(Ref.PersonRef::new).findFirst();
        assertTrue(ruler.isPresent(), "a ruler to slay");
        List<PlayerDeed> deeds = WorldDeeds.of(List.of(Deed.of(Deed.Kind.FIGURE_SLAIN, ruler.get()),
                Deed.of(Deed.Kind.GRUDGE_SETTLED, ruler.get())), w, Optional.empty());
        assertEquals(List.of(PlayerDeed.slain(ruler.get().v())), deeds, "only what changes the ledger goes across");
        TurnResult t = WorldTurn.run(x.s(), x.w().withDeeds(deeds), x.c());
        assertTrue(t.events().stream().anyMatch(e -> e instanceof RealmEvent.PersonDied d
                && d.person().equals(ruler.get().id())), "the slain ruler dies");
    }
}
