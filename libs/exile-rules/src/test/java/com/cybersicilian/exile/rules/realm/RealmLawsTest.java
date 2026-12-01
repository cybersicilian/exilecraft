package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.TitheMoved;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.WarDeclared;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.history.Lineage;
import com.cybersicilian.exile.rules.realm.model.*;
import com.cybersicilian.exile.rules.realm.model.Ids.*;
import com.cybersicilian.exile.rules.realm.people.RankNames;
import com.cybersicilian.exile.rules.realm.step.Purses;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.TownRank;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.cybersicilian.exile.rules.realm.RealmFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/** Laws the review of #1419 pinned: sides never allied, coins never made, everyone named. */
class RealmLawsTest {
    @Test
    void aDefendersAllyBoundToAnAttackersAllyStaysHome() {
        Hand h = new Hand(config(1), 4);
        HouseId a = h.house(SETTLER);
        HouseId d = h.house(SETTLER);
        HouseId allyA = h.house(SETTLER);
        HouseId allyD = h.house(SETTLER);
        h.houses.replaceAll(x -> x.id().equals(a) ? new House(a, x.culture(), x.nameKey(), 1, true, 0, 0) : x);
        h.barony(0, h.adult(a), null, 0, 0);
        Holding goal = h.barony(1, h.adult(d), null, 0, 0);
        h.barony(2, h.adult(allyA), null, 0, 0);
        h.barony(3, h.adult(allyD), null, 0, 0);
        for (int i = 0; i < 4; i++) h.town(i, 5);
        int until = Hand.TURN + 40;
        h.pacts.add(new Pact(a, allyA, Pact.Kind.ALLIANCE, until, false));
        h.pacts.add(new Pact(d, allyD, Pact.Kind.ALLIANCE, until, false));
        h.pacts.add(new Pact(allyA, allyD, Pact.Kind.ALLIANCE, until, false));
        WorldView w = h.world();
        w = new WorldView(w.lands(), w.towns(), w.ties(), w.fought(), w.shocks(),
                List.of(new PlayerOrder(a, PlayerOrder.Kind.DECLARE, goal.id().v())));
        War war = WorldTurn.run(h.state(), w, h.config).events().stream().filter(WarDeclared.class::isInstance)
                .map(e -> ((WarDeclared) e).war()).findFirst().orElseThrow();
        assertEquals(List.of(allyA), war.alliesA(), "the attacker's ally answers");
        assertEquals(List.of(), war.alliesD(), "the defender's ally, bound to the attacker's, stays home");
    }

    @Test
    void aPurseIsDrawnDownWithinTheSeason() {
        TownView t = new TownView(new TownId(1), new LandId(0), TownRank.VILLAGE, 10, 100, 1_000, 1000, 1000, 1, 0, 10,
                false, false);
        Purses p = new Purses();
        assertEquals(100, p.left(t));
        Head head = new Head(1, 0, List.of(), LandId.NONE, List.of(), 0);
        p.record(new TitheMoved(head, new HoldingId(1), new HoldingId(2), t.id(), new TownId(2), 70));
        assertEquals(30, p.left(t), "a later draw sees only what is left");
        p.record(new TitheMoved(head, new HoldingId(1), new HoldingId(2), t.id(), new TownId(2), 60));
        assertEquals(0, p.left(t), "never below empty");
    }

    @Test
    void everyoneIsNamedAndNoTwoHousesShareAName() {
        RealmFixture.Setup f = RealmFixture.setup(3, 40);
        f.genesis().people().forEach(p -> assertFalse(p.given().isEmpty(), "genesis person named"));
        RealmState end = History.run(f.genesis(), f.world(), f.config(), 150, (r, w) -> { }).state();
        Set<String> keys = new HashSet<>();
        for (House x : end.houses()) assertTrue(keys.add(x.nameKey()), "house name " + x.nameKey() + " used twice");
        for (Person p : end.people()) {
            assertTrue(f.config().culture(end.houses().stream().filter(x -> x.id().equals(p.house())).findFirst()
                    .orElseThrow().culture()).names().given().contains(p.given()), "a name from its people's stock");
        }
        for (Lineage l : end.lineages()) assertFalse(l.given().isEmpty(), "the folded dead keep their names");
    }

    @Test
    void houseKeysWalkOnThenTakeACadetNumber() {
        RankNames n = new RankNames("b", "d", "k", "br", "dr", "kr", List.of("Ash"), List.of("Elm", "Oak"));
        assertEquals("house.Oak", n.houseKey(1, Set.of()));
        assertEquals("house.Elm", n.houseKey(1, Set.of("house.Oak")));
        assertEquals("house.Oak.2", n.houseKey(1, Set.of("house.Oak", "house.Elm")));
        assertEquals("Ash", n.givenAt(-7));
    }
}
