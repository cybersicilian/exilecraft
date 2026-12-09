package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.cybersicilian.exile.rules.realm.RealmFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/** Laws the review of #1419 pinned: sides never allied, coins never made, everyone named. */
class RealmLawsTest {
    @Test
    void foundingCouplesAndParentageMatch() {
        for (int seed = 0; seed < 20; seed++) {
            List<Person> people = RealmFixture.setup(seed, 40).genesis().people();
            Map<PersonId, Person> byId = new HashMap<>();
            people.forEach(p -> byId.put(p.id(), p));
            long couples = 0;
            for (Person p : people) {
                if (p.spouse().isPresent()) {
                    Person spouse = byId.get(p.spouse().orElseThrow());
                    assertNotNull(spouse);
                    assertEquals(Optional.of(p.id()), spouse.spouse());
                    assertNotEquals(p.sex(), spouse.sex());
                    couples++;
                }
                if (p.mother().isPresent()) {
                    Person mother = byId.get(p.mother().orElseThrow());
                    Person father = byId.get(p.father().orElseThrow());
                    assertEquals(Person.Sex.FEMALE, mother.sex());
                    assertEquals(Person.Sex.MALE, father.sex());
                    assertEquals(Optional.of(father.id()), mother.spouse());
                }
            }
            assertEquals(24, couples);
        }
    }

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
        // A player's war needs a reason (docs/plans/ck3-layer.md): here a claim on the goal.
        h.claims.add(new Claim(a, goal.id(), Claim.Kind.LOST, 1, Hand.TURN - 1, Cause.GENESIS));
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
    void houseKeysWalkOnThenCoinNamesNeverNumbers() {
        RankNames n = new RankNames("b", "d", "k", "br", "dr", "kr", List.of("Ash", "Bryn", "Cole"),
                List.of("Elm", "Oak"), List.of("Hart", "Fen"), List.of("moor", "dale"));
        assertEquals("house.Oak", n.houseKey(1, Set.of()));
        assertEquals("house.Elm", n.houseKey(1, Set.of("house.Oak")));
        Set<String> used = new HashSet<>(Set.of("house.Oak", "house.Elm"));
        for (int i = 0; i < 12; i++) {
            String k = n.houseKey(i, used);
            assertTrue(used.add(k), "a fresh name " + k);
            assertFalse(k.matches(".*\\d.*"), "no number in " + k);
        }
        assertTrue(used.containsAll(Set.of("house.Hartmoor", "house.Hartdale", "house.Fenmoor", "house.Fendale")),
                "every coined pair before a joined name: " + used);
        assertTrue(used.stream().anyMatch(k -> k.contains("-")), "then two lines joined: " + used);
        assertEquals("Ash", n.givenAt(-6));
        assertEquals("Cole", n.givenFree(0, Set.of("Ash", "Bryn"), Set.of()), "walks past the living");
        assertEquals("Cole", n.givenFree(0, Set.of(), Set.of("Ash", "Bryn")), "a fresh name before an old one");
        assertEquals("Ash", n.givenFree(0, Set.of("Bryn", "Cole"), Set.of("Ash")), "an old name before a living one");
    }

    /** Every founding couple is a woman and a man, so both can have more children, and a mother is a woman (#1765). */
    @Test
    void foundersAreAWomanAndAMan() {
        int couples = 0;
        for (long seed = 1; seed <= 8; seed++) {
            RealmState s = RealmFixture.setup(seed, 40).genesis();
            Map<PersonId, Person> by = new HashMap<>();
            s.people().forEach(p -> by.put(p.id(), p));
            for (Person p : s.people()) {
                String why = "seed " + seed + ": " + p.given() + " (" + p.id().v() + ")";
                if (p.spouse().isPresent()) {
                    assertNotEquals(p.sex(), by.get(p.spouse().get()).sex(), why);
                    couples++;
                }
                p.mother().ifPresent(m -> assertEquals(Person.Sex.FEMALE, by.get(m).sex(), "mother of " + why));
                p.father().ifPresent(f -> assertEquals(Person.Sex.MALE, by.get(f).sex(), "father of " + why));
            }
        }
        assertTrue(couples > 0, "couples checked");
    }

    /**
     * Across many seeds, no one weds within their house, a parent, child, grandparent, grandchild or sibling, someone
     * with a living spouse, or someone of their own given name; and no two living members of a house share a name
     * and ordinal (a reused name always carries the next ordinal).
     */
    @Test
    void marriagesAndNamesKeepTheirLaws() {
        int weddings = 0;
        int regnal = 0;
        for (long seed = 1; seed <= 8; seed++) {
            RealmFixture.Setup f = RealmFixture.setup(seed, 40);
            Map<Integer, Person> known = new HashMap<>();
            f.genesis().people().forEach(p -> known.put(p.id().v(), p));
            Map<Integer, Integer> spouse = new HashMap<>();
            f.genesis().people().forEach(p -> p.spouse().ifPresent(s -> spouse.put(p.id().v(), s.v())));
            Set<Integer> dead = new HashSet<>();
            long at = seed;
            int[] counts = new int[2];
            History.run(f.genesis(), f.world(), f.config(), 300, (r, w) -> {
                for (RealmEvent e : r.events()) {
                    switch (e) {
                        case PersonBorn b -> known.put(b.person().id().v(), b.person());
                        case HouseRaised h -> known.put(h.founder().id().v(), h.founder());
                        case PersonDied d -> dead.add(d.person().v());
                        case Married m -> {
                            Person a = known.get(m.a().v());
                            Person b = known.get(m.b().v());
                            String why = "seed " + at + ": " + a.given() + " (" + a.id().v() + ") wed " + b.given()
                                    + " (" + b.id().v() + ")";
                            assertNotEquals(a.house(), b.house(), "one house, " + why);
                            assertNotEquals(a.given(), b.given(), "one name, " + why);
                            assertFalse(kin(known, a, b) || kin(known, b, a), "close kin, " + why);
                            for (Person p : List.of(a, b)) {
                                Integer s = spouse.get(p.id().v());
                                assertTrue(s == null || dead.contains(s), "a living spouse, " + why);
                            }
                            spouse.put(a.id().v(), b.id().v());
                            spouse.put(b.id().v(), a.id().v());
                            counts[0]++;
                        }
                        default -> { }
                    }
                }
                Map<String, Person> living = new HashMap<>();
                for (Person p : r.next().people()) {
                    if (!p.alive()) continue;
                    if (p.ordinal() > 1 && r.baseTurn() % 40 == 0) counts[1]++;
                    Person twin = living.put(p.house().v() + "/" + p.given() + "/" + p.ordinal(), p);
                    assertNull(twin, "seed " + at + ": two living " + p.given() + " " + p.ordinal()
                            + " in one house at turn " + r.baseTurn());
                }
            });
            weddings += counts[0];
            regnal += counts[1];
        }
        assertTrue(weddings >= 100, "many weddings checked: " + weddings);
        assertTrue(regnal > 0, "some regnal names: " + regnal);
    }

    /** {@code b} is {@code a}'s parent, grandparent or sibling. */
    private static boolean kin(Map<Integer, Person> known, Person a, Person b) {
        List<Integer> parents = new ArrayList<>();
        for (Optional<PersonId> p : List.of(a.father(), a.mother())) p.ifPresent(x -> parents.add(x.v()));
        if (parents.contains(b.id().v())) return true;
        for (int p : parents) {
            Person pp = known.get(p);
            if (pp == null) continue;
            if (pp.father().map(PersonId::v).equals(Optional.of(b.id().v()))
                    || pp.mother().map(PersonId::v).equals(Optional.of(b.id().v()))) return true;
        }
        return (a.father().isPresent() && a.father().equals(b.father()))
                || (a.mother().isPresent() && a.mother().equals(b.mother()));
    }
}
