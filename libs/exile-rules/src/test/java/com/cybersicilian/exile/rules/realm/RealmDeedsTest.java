package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Apply;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.PlayerDeed;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #1662: players' deeds read into the world turn (docs/exile-ai.md § Deeds). A slain holder dies and the title passes;
 * a slain heir is passed over, so the next succession changes; a returned heirloom is its house's again; a backed claim
 * gains a degree. Every season folds exactly.
 */
class RealmDeedsTest {
    private record Run(RealmState s, WorldView w, TurnConfig c, Geo geo) {
        TurnResult turn(List<PlayerDeed> deeds) {
            TurnResult r = WorldTurn.run(s, w.withDeeds(deeds), c, geo);
            assertEquals(r.next(), Apply.fold(s, r.events()), "the season folds");
            return r;
        }

        Index ix() {
            return new Index(s, w, geo, c);
        }
    }

    private static Run start() {
        RealmFixture.Setup f = RealmFixture.setup(11, 40);
        History.Outcome o = History.run(f.genesis(), f.world(), f.config(), 60, (r, w) -> { });
        return new Run(o.state(), o.world(), f.config(), Geo.of(f.lands()));
    }

    private static boolean died(TurnResult r, PersonId p) {
        return r.events().stream().anyMatch(e -> e instanceof RealmEvent.PersonDied d && d.person().equals(p));
    }

    private static Optional<PersonId> heir(TurnResult r, HoldingId h) {
        return r.events().stream().filter(e -> e instanceof RealmEvent.HeirSucceeded s && s.holding().equals(h))
                .map(e -> ((RealmEvent.HeirSucceeded) e).heir()).findFirst();
    }

    @Test
    void aSlainHeirChangesTheNextSuccession() {
        Run r = start();
        Index ix = r.ix();
        int checked = 0;
        for (Holding h : r.s().holdings()) {
            if (h.holder().isEmpty()) continue;
            PersonId holder = h.holder().get();
            if (ix.seated(holder) || !ix.person(holder).alive()) continue;
            TurnResult first = r.turn(List.of(PlayerDeed.slain(holder.v())));
            assertTrue(died(first, holder), "the slain holder dies");
            Optional<PersonId> heir = heir(first, h.id());
            if (heir.isEmpty()) continue;
            TurnResult second = r.turn(List.of(PlayerDeed.slain(holder.v()), PlayerDeed.slain(heir.get().v())));
            assertTrue(died(second, heir.get()), "the slain heir dies");
            assertNotEquals(heir, heir(second, h.id()), "the slain heir is passed over");
            if (++checked >= 3) break;
        }
        assertTrue(checked > 0, "some title had an heir to slay");
    }

    @Test
    void aReturnedHeirloomGoesHomeAndABackedClaimGrows() {
        Run r = start();
        Optional<Artifact> held = r.s().artifacts().stream().filter(a -> a.holder().isPresent()).findFirst();
        assertTrue(held.isPresent(), "a held heirloom");
        Artifact a = held.get();
        HouseId home = r.s().houses().stream().filter(House::living).map(House::id)
                .filter(h -> !a.holder().get().equals(h)).findFirst().orElseThrow();
        TurnResult moved = r.turn(List.of(new PlayerDeed(PlayerDeed.Kind.RETURNED, a.id().v(), home.v())));
        assertTrue(moved.events().stream().anyMatch(e -> e instanceof RealmEvent.ArtifactMoved m
                && m.artifact().equals(a.id()) && m.to().equals(Optional.of(home))), "the heirloom goes home");

        Index ix = r.ix();
        Optional<Claim> weak = r.s().claims().stream().filter(c -> c.strength() < 3 && ix.holding(c.on()) != null
                && ix.house(c.house()).living()).findFirst();
        assertTrue(weak.isPresent(), "a claim to back");
        Claim c = weak.get();
        int best = r.s().claims().stream().filter(x -> x.house().equals(c.house()) && x.on().equals(c.on()))
                .mapToInt(Claim::strength).max().orElseThrow();
        TurnResult backed = r.turn(List.of(new PlayerDeed(PlayerDeed.Kind.BACKED, c.house().v(), c.on().v())));
        if (best < 3) {
            assertTrue(backed.events().stream().anyMatch(e -> e instanceof RealmEvent.ClaimGained g
                    && g.claim().house().equals(c.house()) && g.claim().on().equals(c.on())
                    && g.claim().strength() == best + 1), "the backed claim gains a degree");
        }
    }
}
