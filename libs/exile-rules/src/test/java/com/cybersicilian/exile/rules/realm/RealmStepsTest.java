package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Power;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.Ledger;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.*;
import com.cybersicilian.exile.rules.realm.model.Ids.*;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.SuccessionLaw;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.step.Heirs;
import com.cybersicilian.exile.rules.realm.world.TieView;
import com.cybersicilian.exile.rules.realm.world.TownRank;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import com.cybersicilian.exile.rules.story.Deed;
import com.cybersicilian.exile.rules.story.Ref;
import org.junit.jupiter.api.Test;

import java.util.*;

import static com.cybersicilian.exile.rules.realm.RealmFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/** Each rule on a hand-built state. */
class RealmStepsTest {
    private static final Person.Sex F = Person.Sex.FEMALE;
    private static final Person.Sex M = Person.Sex.MALE;

    @Test
    void slainHeirIsPassedOverInNextSuccession() {
        Hand h = new Hand(config(1), 3);
        Person[] f = family(h, h.house(SETTLER));
        Holding title = h.barony(0, f[0], null, 0, 0);
        h.dies(f[0]);
        WorldView w = h.world();
        Deed slain = Deed.of(Deed.Kind.FIGURE_SLAIN, Ref.of(f[3].id()));
        WorldView withDeed = new WorldView(w.lands(), w.towns(), w.ties(), w.fought(), w.shocks(), w.orders(),
                List.of(slain, slain));
        TurnResult result = WorldTurn.run(h.state(), withDeed, h.config);
        assertEquals(1, result.events().stream().filter(e -> e instanceof PersonDied d
                && d.person().equals(f[3].id())).count());
        assertTrue(result.events().stream().anyMatch(e -> e instanceof HeirSucceeded s
                && s.holding().equals(title.id()) && s.heir().equals(f[4].id())));
        assertEquals(result, WorldTurn.run(h.state(), withDeed, h.config));
    }

    @Test
    void returnedHeirloomAndBackedClaimBecomeRealmEvents() {
        Hand h = new Hand(config(1), 3);
        HouseId claimant = h.house(SETTLER);
        Person heir = h.adult(claimant);
        Person holder = h.adult(h.house(GLEANING));
        Holding title = h.barony(0, holder, null, 0, 0);
        Artifact artifact = new Artifact(new ArtifactId(h.nextId()), Artifact.Form.RING, "iron", holder.id(),
                Optional.of(holder.house()), Optional.empty(), Optional.empty(), List.of());
        Claim claim = new Claim(claimant, title.id(), Claim.Kind.BLOOD, 1, Hand.TURN - 1, Cause.GENESIS);
        RealmState base = h.state();
        RealmState state = new RealmState(base.version(), base.turn(), base.nextId(), base.holdings(), base.houses(),
                base.people(), base.lineages(), List.of(claim), base.grudges(), base.wars(), base.pacts(), base.pending(),
                List.of(artifact), base.sites(), base.beasts(), base.plots(), base.deJure());
        WorldView w = h.world();
        Deed returned = Deed.of(Deed.Kind.ARTIFACT_RETURNED, Ref.of(artifact.id()), Ref.of(heir.id()));
        Deed backed = Deed.of(Deed.Kind.CLAIM_BACKED, Ref.of(heir.id()), Ref.of(title.id()));
        WorldView input = new WorldView(w.lands(), w.towns(), w.ties(), w.fought(), w.shocks(), w.orders(),
                List.of(returned, returned, backed, backed));
        TurnResult result = WorldTurn.run(state, input, h.config);
        assertEquals(1, result.events().stream().filter(e -> e instanceof ArtifactMoved m
                && m.artifact().equals(artifact.id()) && m.to().equals(Optional.of(claimant))).count());
        assertEquals(1, result.events().stream().filter(e -> e instanceof ClaimGained c
                && c.claim().house().equals(claimant) && c.claim().on().equals(title.id())
                && c.claim().strength() == 2).count());
        assertEquals(result, WorldTurn.run(state, input, h.config));
    }

    @Test
    void loyaltyReachAndOddsAtSamplePoints() {
        assertEquals(0, Power.loyalty(-50));
        assertEquals(500, Power.loyalty(0));
        assertEquals(1000, Power.loyalty(50));
        assertEquals(0, Power.loyalty(-100));
        assertEquals(1000, Power.reach(0));
        assertEquals(500, Power.reach(4));
        assertEquals(200, Power.reach(8));
        assertEquals(0.5, Power.siegeOdds(700, 700), 1e-12);
        assertEquals(0.25, Power.revoltChance(600, 1000), 1e-12);
        assertEquals(0.0012, Power.deathChance(120), 1e-12);
        assertEquals(0.25, Power.deathChance(2000), 1e-12);
    }

    @Test
    void townRankMirrorsCommonsTierByName() {
        // Commons economy.Tier: HAMLET, VILLAGE, TOWN, CITY (the glue's adapter maps by name).
        assertEquals(List.of("HAMLET", "VILLAGE", "TOWN", "CITY"),
                Arrays.stream(TownRank.values()).map(Enum::name).toList());
    }

    private Person[] family(Hand h, HouseId house) {
        Person grand = h.person(house, 0, M, null, null);
        Person d = h.person(house, 100, M, null, grand);
        Person sib = h.person(house, 110, F, null, grand);
        Person spouse = h.person(house, 105, F, null, null);
        Person elder = h.person(house, 200, F, spouse, d);
        Person younger = h.person(house, 220, M, spouse, d);
        h.marry(d, spouse);
        return new Person[]{d, sib, spouse, elder, younger};
    }

    @Test
    void eldestChildTakesUnderEldestChildLaw() {
        Hand h = new Hand(config(1), 3);
        Person[] f = family(h, h.house(SETTLER));
        Holding b = h.barony(0, f[0], null, 0, 0);
        h.dies(f[0]);
        Heirs.Pick p = Heirs.pick(h.index(), b, h.index().person(f[0].id())).orElseThrow();
        assertEquals(f[3].id(), p.heir().id());
        assertTrue(p.law());
    }

    @Test
    void siblingTakesUnderEldestKinLaw() {
        Hand h = new Hand(config(1), 3);
        Person[] f = family(h, h.house(GLEANING));
        Holding b = h.barony(0, f[0], null, 0, 0);
        h.dies(f[0]);
        assertEquals(f[1].id(), Heirs.pick(h.index(), b, h.index().person(f[0].id())).orElseThrow().heir().id());
    }

    @Test
    void spouseFallsBackWithDoubtedLegitimacy() {
        Hand h = new Hand(config(1), 3);
        HouseId house = h.house(SETTLER);
        Person d = h.person(house, 100, M, null, null);
        Person wife = h.person(h.house(ARTIFICER), 110, F, null, null);
        h.marry(d, wife);
        Holding b = h.barony(0, d, null, 0, 0);
        h.dies(d);
        Heirs.Pick p = Heirs.pick(h.index(), b, h.index().person(d.id())).orElseThrow();
        assertEquals(wife.id(), p.heir().id());
        assertFalse(p.law());
        assertTrue(p.viaMarriage());
    }

    @Test
    void electiveVassalsVoteByPowerAndOpinion() {
        Hand h = new Hand(config(1), 3);
        Person[] f = family(h, h.house(ARTIFICER));
        Holding duchy = h.duchy(f[0]);
        Person bold = h.adult(h.house(ARTIFICER));
        Person meek = h.adult(h.house(ARTIFICER));
        h.barony(0, bold, duchy, -40, 150);
        h.barony(1, meek, duchy, 60, 150);
        h.town(0, 30);
        h.town(1, 5);
        h.dies(f[0]);
        Heirs.Pick p = Heirs.pick(h.index(), duchy, h.index().person(f[0].id())).orElseThrow();
        assertEquals(bold.id(), p.heir().id(), "the strong unhappy vassal elects itself");
    }

    @Test
    void appointedGoesToTheLiegesStrongestVassal() {
        Hand h = new Hand(config(1), 3);
        Person lord = h.adult(h.house(HOLLOWED));
        Holding duchy = h.duchy(lord);
        Person d = h.adult(h.house(HOLLOWED));
        Person strong = h.adult(h.house(HOLLOWED));
        Holding b = h.barony(0, d, duchy, 0, 300);
        h.barony(1, strong, duchy, 0, 300);
        h.town(1, 12);
        h.dies(d);
        assertEquals(strong.id(), Heirs.pick(h.index(), b, h.index().person(d.id())).orElseThrow().heir().id());
    }

    @Test
    void partitionSplitsLesserBaroniesAmongTheChildren() {
        TurnConfig base = config(1);
        SortedMap<CultureId, Culture> cs = new TreeMap<>(base.cultures());
        Culture s = cs.get(SETTLER);
        cs.put(SETTLER, new Culture(s.id(), SuccessionLaw.PARTITION, s.fairTithe(), s.levyShare(), s.baseline(), 0,
                s.conquest(), s.sacks(), s.claimMemory(), s.grudgeDecay(), s.maxWarTurns(), s.fertility(),
                s.maxChildren(), s.landed(), s.marriesWith(), s.alwaysHostile(), s.prefers(), s.rulerTraitWeights(),
                s.names(), s.materials(), s.settlesBy()));
        Hand h = new Hand(new TurnConfig(base.version(), 1, cs, base.tuning()), 3);
        Person[] f = family(h, h.house(SETTLER));
        Holding duchy = h.duchy(f[0]);
        h.barony(0, f[0], duchy, 0, 0);
        Holding second = h.barony(1, f[0], duchy, 0, 0);
        h.town(0, 5);
        h.town(1, 5);
        h.dies(f[0]);
        TurnResult r = WorldTurn.run(h.state(), h.world(), h.config);
        assertTrue(r.events().stream().anyMatch(e -> e instanceof HeirSucceeded s2 && s2.holding().equals(duchy.id())
                && s2.heir().equals(f[3].id())), "the eldest takes the duchy");
        assertTrue(r.events().stream().anyMatch(e -> e instanceof TitleSplit t && t.heir().equals(f[4].id())
                && t.liege().equals(duchy.id())), "a younger child gets a barony as a vassal");
        assertTrue(r.next().holdings().stream().anyMatch(x -> x.id().equals(second.id())
                && x.holder().equals(Optional.of(f[4].id()))));
    }

    @Test
    void aGrudgePassesToTheHeirAtHalfHeat() {
        Hand h = new Hand(config(1), 3);
        HouseId a = h.house(SETTLER);
        HouseId b = h.house(SETTLER);
        Person d = h.adult(a);
        Person heir = h.adult(b);
        Holding bar = h.barony(0, d, null, 0, 0);
        h.grudges.add(new Grudge(new GrudgeId(h.nextId()), a, b, Grudge.Tag.SACKED, 60, Optional.empty(), 1,
                Cause.GENESIS));
        Ledger led = Ledger.of(h.state());
        led.apply(new HeirSucceeded(new Head(h.nextId(), Hand.TURN, List.of(), LandId.NONE, List.of(), 35),
                bar.id(), Optional.of(d.id()), a, heir.id(), b, 40, true, true));
        Grudge g = led.state().grudges().get(0);
        assertEquals(30, g.heat());
        assertEquals(b, g.holder());
    }

    @Test
    void aSouredAllianceBreaksIntoABetrayal() {
        Hand h = new Hand(config(1), 3);
        HouseId a = h.house(SETTLER);
        HouseId b = h.house(SETTLER);
        h.barony(0, h.adult(a), null, 0, 0);
        h.barony(1, h.adult(b), null, 0, 0);
        h.town(0, 5);
        h.town(1, 5);
        h.ties.add(new TieView(new TownId(1), new TownId(2), -80));
        h.pacts.add(new Pact(a, b, Pact.Kind.ALLIANCE, Hand.TURN + 20, false));
        List<RealmEvent> ev = WorldTurn.run(h.state(), h.world(), h.config).events();
        assertTrue(ev.stream().anyMatch(e -> e instanceof PactBroken));
        assertTrue(ev.stream().anyMatch(e -> e instanceof GrudgeSworn g && g.grudge().tag() == Grudge.Tag.BETRAYED
                && g.grudge().heat() == 70));
    }

    /** A liege whose own towns levy 20 fighters, and two TAXED, unhappy vassals levying {@code each}. */
    private static List<RealmEvent> demand(int each, boolean proud) {
        Hand h = new Hand(config(1), 4);
        HouseId lh = h.house(SETTLER);
        Person lord = proud ? h.adult(lh, TraitTag.PROUD) : h.adult(lh, TraitTag.HUMBLE);
        Holding duchy = h.duchy(lord);
        h.barony(0, lord, duchy, 0, 0);
        h.barony(1, h.adult(h.house(SETTLER)), duchy, -60, 200);
        h.barony(2, h.adult(h.house(SETTLER)), duchy, -60, 200);
        h.town(0, 20);
        h.town(1, each);
        h.town(2, each);
        return WorldTurn.run(h.state(), h.world(), h.config).events();
    }

    private static boolean has(List<RealmEvent> ev, Class<? extends RealmEvent> k) {
        return ev.stream().anyMatch(k::isInstance);
    }

    @Test
    void demandThresholdsAtTheirEdges() {
        assertFalse(has(demand(4, true), FactionFormed.class), "F = 0.4·P_own: no demand");
        List<RealmEvent> half = demand(5, true);
        assertTrue(has(half, FactionFormed.class), "F = 0.5·P_own: a demand");
        assertTrue(has(half, DemandRefused.class), "a proud liege refuses below 0.8");
        assertTrue(has(demand(5, false), DemandGranted.class), "a humble liege grants at 0.35 or more");
        assertTrue(has(demand(8, true), DemandGranted.class), "F = 0.8·P_own: even the proud grant");
        assertFalse(has(demand(7, true), DemandGranted.class), "F = 0.7·P_own: the proud refuse");
    }
}
