package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Diplomacy;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ClaimGained;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.GrudgeSworn;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PactBroken;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PactMade;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.TitheMoved;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.WarDeclared;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.Ids.WarId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw;
import com.cybersicilian.exile.rules.realm.world.Gift;
import com.cybersicilian.exile.rules.realm.step.CouncilOptions;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.TieView;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.cybersicilian.exile.rules.realm.RealmFixture.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The realms' diplomacy (docs/plans/realm-politics-deepening.md phases 4 to 6): trade pacts and the embargo a war
 * brings (#1916), tributaries (#1917), and gifts (#1918). Each on a hand-built world of two to four baronies in a row.
 */
class RealmDiplomacyTest {
    /** Two free baronies side by side, a town each, their towns standing at {@code tie}. */
    private static Hand pair(HouseId[] out, int tie, int guardsA, int guardsB, boolean samePeople) {
        Hand h = new Hand(config(1), 2);
        out[0] = h.house(SETTLER);
        out[1] = h.house(samePeople ? SETTLER : ARTIFICER);
        h.barony(0, h.adult(out[0]), null, 0, 0);
        h.barony(1, h.adult(out[1]), null, 0, 0);
        h.town(0, guardsA);
        h.town(1, guardsB);
        h.ties.add(new TieView(new TownId(1), new TownId(2), tie));
        return h;
    }

    private static List<Pact> made(List<RealmEvent> ev, Pact.Kind kind) {
        return ev.stream().filter(PactMade.class::isInstance).map(e -> ((PactMade) e).pact())
                .filter(p -> p.kind() == kind).toList();
    }

    private static List<PactBroken> broken(List<RealmEvent> ev, Pact.Kind kind) {
        return ev.stream().filter(PactBroken.class::isInstance).map(e -> (PactBroken) e)
                .filter(p -> p.kind() == kind).toList();
    }

    // --- trade pacts and embargoes (#1916) ---

    @Test
    void borderingRealmsAtGoodStandingOpenTheirRoads() {
        HouseId[] hs = new HouseId[2];
        Hand h = pair(hs, Diplomacy.TRADE_AT + 5, 5, 5, true);
        assertEquals(TradeLaw.Kind.TOLLED, TradeLaw.of(h.index(), hs[0], hs[1]).kind(), "a toll before the pact");
        TurnResult r = WorldTurn.run(h.state(), h.world(), h.config);
        List<Pact> pacts = made(r.events(), Pact.Kind.TRADE);
        assertEquals(1, pacts.size());
        assertTrue(pacts.get(0).between(hs[0], hs[1]));
        assertEquals(Hand.TURN + Diplomacy.TRADE_TURNS, pacts.get(0).untilTurn());

        h.pacts.add(pacts.get(0));
        TradeLaw.Passage open = TradeLaw.of(h.index(), hs[0], hs[1]);
        assertEquals(TradeLaw.Kind.OPEN, open.kind());
        assertEquals(TradeLaw.Why.PACT, open.why());
        assertEquals(Diplomacy.TRADE_AT + 5 + Diplomacy.TRADE_STANDING, open.standing(), "the pact adds to standing");
        assertTrue(made(WorldTurn.run(h.state(), h.world(), h.config).events(), Pact.Kind.TRADE).isEmpty(),
                "a pact that stands is not made again");
    }

    @Test
    void coolRealmsDoNotTreatAndASouredPactIsBrokenOffWithoutAGrudge() {
        HouseId[] hs = new HouseId[2];
        Hand cool = pair(hs, Diplomacy.TRADE_AT - 5, 5, 5, true);
        assertTrue(made(WorldTurn.run(cool.state(), cool.world(), cool.config).events(), Pact.Kind.TRADE).isEmpty());

        Hand sour = pair(hs, -20, 9, 5, true);
        sour.pacts.add(new Pact(hs[0], hs[1], Pact.Kind.TRADE, Hand.TURN + 20, false));
        List<RealmEvent> ev = WorldTurn.run(sour.state(), sour.world(), sour.config).events();
        List<PactBroken> off = broken(ev, Pact.Kind.TRADE);
        assertEquals(1, off.size());
        assertEquals(hs[0], off.get(0).breaker(), "the stronger shuts its roads");
        assertTrue(ev.stream().noneMatch(GrudgeSworn.class::isInstance), "shut roads betray nobody");
    }

    @Test
    void aPlayerHouseTreatsOnlyByItsOrder() {
        HouseId[] hs = new HouseId[2];
        Hand h = pair(hs, Diplomacy.TRADE_AT + 5, 5, 5, true);
        HouseId player = hs[0];
        h.houses.replaceAll(x -> x.id().equals(player) ? new House(player, x.culture(), x.nameKey(), 1, true, 0, 0) : x);
        assertTrue(made(WorldTurn.run(h.state(), h.world(), h.config).events(), Pact.Kind.TRADE).isEmpty(),
                "nobody binds a player house without its asking");
        Holding theirs = h.index().realm(hs[1]).orElseThrow();
        assertTrue(new CouncilOptions(h.index(), player, Optional.empty(), Optional.empty()).canTreat(hs[1]));
        WorldView w = h.world();
        w = new WorldView(w.lands(), w.towns(), w.ties(), w.fought(), w.shocks(),
                List.of(new PlayerOrder(player, PlayerOrder.Kind.TREAT, theirs.id().v())));
        assertEquals(1, made(WorldTurn.run(h.state(), w, h.config).events(), Pact.Kind.TRADE).size());
    }

    @Test
    void aWarShutsTheRoadsOfBothSidesAndTheirAllies() {
        Hand h = new Hand(config(1), 4);
        HouseId a = h.house(SETTLER);
        HouseId d = h.house(SETTLER);
        HouseId allyA = h.house(SETTLER);
        HouseId bystander = h.house(SETTLER);
        h.houses.replaceAll(x -> x.id().equals(a) ? new House(a, x.culture(), x.nameKey(), 1, true, 0, 0) : x);
        h.barony(0, h.adult(a), null, 0, 0);
        Holding goal = h.barony(1, h.adult(d), null, 0, 0);
        h.barony(2, h.adult(allyA), null, 0, 0);
        h.barony(3, h.adult(bystander), null, 0, 0);
        for (int i = 0; i < 4; i++) h.town(i, 5);
        // Every pact here stands on good terms, so only the war can break one.
        for (int i = 1; i < 4; i++) h.ties.add(new TieView(new TownId(i), new TownId(i + 1), 50));
        int until = Hand.TURN + 40;
        h.pacts.add(new Pact(a, allyA, Pact.Kind.ALLIANCE, until, false));
        h.pacts.add(new Pact(a, d, Pact.Kind.TRADE, until, false));
        h.pacts.add(new Pact(allyA, d, Pact.Kind.TRADE, until, false));
        h.pacts.add(new Pact(bystander, allyA, Pact.Kind.TRADE, until, false));
        h.claims.add(new Claim(a, goal.id(), Claim.Kind.LOST, 1, Hand.TURN - 1, Cause.GENESIS));
        WorldView w = h.world();
        w = new WorldView(w.lands(), w.towns(), w.ties(), w.fought(), w.shocks(),
                List.of(new PlayerOrder(a, PlayerOrder.Kind.DECLARE, goal.id().v())));
        List<RealmEvent> ev = WorldTurn.run(h.state(), w, h.config).events();
        assertTrue(ev.stream().anyMatch(WarDeclared.class::isInstance));
        List<PactBroken> off = broken(ev, Pact.Kind.TRADE);
        assertTrue(off.stream().anyMatch(p -> p.breaker().equals(a) && p.other().equals(d)), "the attacker's own pact");
        assertTrue(off.stream().anyMatch(p -> p.breaker().equals(allyA) && p.other().equals(d)), "its ally's pact");
        assertEquals(2, off.size(), "each pact is broken off once");
        assertTrue(off.stream().noneMatch(p -> p.breaker().equals(bystander) || p.other().equals(bystander)),
                "a pact that does not cross the war stands");
    }

    @Test
    void anAllyThatStaysOutOfTheWarStillShutsItsRoads() {
        Hand h = new Hand(config(1), 3);
        HouseId a = h.house(SETTLER);
        HouseId enemy = h.house(SETTLER);
        HouseId ally = h.house(SETTLER);
        h.barony(0, h.adult(a), null, 0, 0);
        Holding goal = h.barony(1, h.adult(enemy), null, 0, 0);
        h.barony(2, h.adult(ally), null, 0, 0);
        for (int i = 0; i < 3; i++) h.town(i, 5);
        h.ties.add(new TieView(new TownId(2), new TownId(3), 50));
        assertNotEquals(TradeLaw.Kind.CLOSED, TradeLaw.of(h.index(), ally, enemy).kind());
        h.pacts.add(new Pact(a, ally, Pact.Kind.ALLIANCE, Hand.TURN + 40, false));
        h.wars.add(new War(new WarId(h.nextId()), a, enemy, List.of(), List.of(), War.Casus.HOSTILITY, goal.id(), 0,
                Hand.TURN - 1, 0, 0, new Cause(2, Hand.TURN - 1)));
        TradeLaw.Passage p = TradeLaw.of(h.index(), ally, enemy);
        assertEquals(TradeLaw.Kind.CLOSED, p.kind());
        assertEquals(TradeLaw.Why.ALLY_AT_WAR, p.why());
        assertEquals(TradeLaw.Why.WAR, TradeLaw.of(h.index(), a, enemy).why());
        assertTrue(made(WorldTurn.run(h.state(), h.world(), h.config).events(), Pact.Kind.TRADE).stream()
                .noneMatch(t -> t.between(ally, enemy)), "no trade pact across an embargo");
    }

    // --- tributaries (#1917) ---

    /** Whether, over the seeds, the strong realm's asking ends in a tribute; {@code claims} counts refusals. */
    private static int asked(int tie, int[] claims) {
        int paid = 0;
        for (long seed = 1; seed <= 200; seed++) {
            HouseId[] hs = new HouseId[2];
            Hand h = new Hand(config(seed), 2);
            hs[0] = h.house(SETTLER);
            hs[1] = h.house(ARTIFICER);
            h.barony(0, h.adult(hs[0]), null, 0, 0);
            h.barony(1, h.adult(hs[1]), null, 0, 0);
            h.town(0, 30);
            h.town(1, 5);
            h.ties.add(new TieView(new TownId(1), new TownId(2), tie));
            List<RealmEvent> ev = WorldTurn.run(h.state(), h.world(), h.config).events();
            for (Pact p : made(ev, Pact.Kind.TRIBUTE)) {
                assertEquals(Optional.of(hs[1]), p.payer(), "the weaker pays");
                assertEquals(Optional.of(hs[0]), p.protector());
                paid++;
            }
            claims[0] += (int) ev.stream().filter(e -> e instanceof ClaimGained c && c.claim().kind() == Claim.Kind.TRIBUTE
                    && c.claim().house().equals(hs[0])).count();
        }
        return paid;
    }

    @Test
    void aWeakRealmAskedForTributePaysOrRefuses() {
        int[] claims = {0};
        int paid = asked(10, claims);
        assertTrue(paid > 0 && paid < 40, "asked about one season in twenty: " + paid + " of 200");
        assertEquals(0, claims[0], "on fair terms it pays");

        claims[0] = 0;
        assertEquals(0, asked(Diplomacy.TRIBUTE_ACCEPT_AT - 10, claims), "on bad terms it refuses");
        assertTrue(claims[0] > 0, "and refusing is a reason for war");
    }

    @Test
    void realmsOfOnePeopleOrNearEqualPowerAskNoTribute() {
        for (long seed = 1; seed <= 200; seed++) {
            HouseId[] hs = new HouseId[2];
            Hand same = pair(hs, 10, 30, 5, true);
            assertTrue(made(WorldTurn.run(same.state(), same.world(), config(seed)).events(), Pact.Kind.TRIBUTE).isEmpty());
            Hand near = pair(hs, 10, 10, 5, false);
            assertTrue(made(WorldTurn.run(near.state(), near.world(), config(seed)).events(), Pact.Kind.TRIBUTE).isEmpty());
        }
    }

    @Test
    void aTributaryRendersATenthOfItsSeatsIncomeEachSeason() {
        HouseId[] hs = new HouseId[2];
        Hand h = pair(hs, 10, 30, 5, false);
        h.pacts.add(Pact.tribute(hs[1], hs[0], Hand.TURN + 40));
        List<RealmEvent> ev = WorldTurn.run(h.state(), h.world(), h.config).events();
        List<TitheMoved> moved = ev.stream().filter(TitheMoved.class::isInstance).map(e -> (TitheMoved) e).toList();
        assertEquals(1, moved.size());
        assertEquals(new TownId(2), moved.get(0).fromTown());
        assertEquals(new TownId(1), moved.get(0).toTown());
        assertEquals(1_000L * Diplomacy.TRIBUTE_RATE / 1000, moved.get(0).copper());
        assertTrue(broken(ev, Pact.Kind.TRIBUTE).isEmpty());
        assertTrue(made(ev, Pact.Kind.GOODWILL).isEmpty(), "a tributary sends no gift besides");
    }

    @Test
    void aProtectorAnswersForItsTributary() {
        Hand h = new Hand(config(1), 3);
        HouseId a = h.house(SETTLER);
        HouseId weak = h.house(SETTLER);
        HouseId protector = h.house(ARTIFICER);
        h.houses.replaceAll(x -> x.id().equals(a) ? new House(a, x.culture(), x.nameKey(), 1, true, 0, 0) : x);
        h.barony(0, h.adult(a), null, 0, 0);
        Holding goal = h.barony(1, h.adult(weak), null, 0, 0);
        h.barony(2, h.adult(protector), null, 0, 0);
        h.town(0, 5);
        h.town(1, 5);
        h.town(2, 30);
        h.pacts.add(Pact.tribute(weak, protector, Hand.TURN + 40));
        h.claims.add(new Claim(a, goal.id(), Claim.Kind.LOST, 1, Hand.TURN - 1, Cause.GENESIS));
        WorldView w = h.world();
        w = new WorldView(w.lands(), w.towns(), w.ties(), w.fought(), w.shocks(),
                List.of(new PlayerOrder(a, PlayerOrder.Kind.DECLARE, goal.id().v())));
        War war = WorldTurn.run(h.state(), w, h.config).events().stream().filter(WarDeclared.class::isInstance)
                .map(e -> ((WarDeclared) e).war()).findFirst().orElseThrow();
        assertEquals(List.of(protector), war.alliesD(), "the protector joins its tributary's defence");
    }

    @Test
    void protectorAndTributaryDoNotFightEachOther() {
        HouseId[] hs = new HouseId[2];
        Hand h = pair(hs, 10, 30, 5, false);
        h.pacts.add(Pact.tribute(hs[1], hs[0], Hand.TURN + 40));
        HouseId player = hs[0];
        h.houses.replaceAll(x -> x.id().equals(player) ? new House(player, x.culture(), x.nameKey(), 1, true, 0, 0) : x);
        Holding goal = h.index().realm(hs[1]).orElseThrow();
        h.claims.add(new Claim(player, goal.id(), Claim.Kind.LOST, 1, Hand.TURN - 1, Cause.GENESIS));
        WorldView w = h.world();
        w = new WorldView(w.lands(), w.towns(), w.ties(), w.fought(), w.shocks(),
                List.of(new PlayerOrder(player, PlayerOrder.Kind.DECLARE, goal.id().v())));
        assertTrue(WorldTurn.run(h.state(), w, h.config).events().stream().noneMatch(WarDeclared.class::isInstance));
    }

    @Test
    void aTributaryThatFallsOutOrOutgrowsItsProtectorStopsPayingAndGivesACasus() {
        HouseId[] hs = new HouseId[2];
        for (Hand h : List.of(pair(hs, Diplomacy.TRIBUTE_BREAK - 20, 30, 5, false), pair(hs, 10, 30, 25, false))) {
            h.pacts.add(Pact.tribute(h.houses.get(1).id(), h.houses.get(0).id(), Hand.TURN + 40));
            HouseId payer = h.houses.get(1).id();
            HouseId protector = h.houses.get(0).id();
            Holding realm = h.index().realm(payer).orElseThrow();
            TurnResult r = WorldTurn.run(h.state(), h.world(), h.config);
            List<RealmEvent> ev = r.events();
            List<PactBroken> off = broken(ev, Pact.Kind.TRIBUTE);
            assertEquals(1, off.size());
            assertEquals(payer, off.get(0).breaker());
            assertTrue(r.next().pacts().stream().noneMatch(p -> p.kind() == Pact.Kind.TRIBUTE),
                    "the broken tribute leaves the ledger (#3471)");
            assertTrue(ev.stream().anyMatch(e -> e instanceof ClaimGained c && c.claim().kind() == Claim.Kind.TRIBUTE
                    && c.claim().house().equals(protector) && c.claim().on().equals(realm.id())),
                    "the protector holds a claim for it");
        }
    }

    // --- gifts (#1918) ---

    @Test
    void aGiftRaisesStandingTheNextSeason() {
        HouseId[] hs = new HouseId[2];
        Hand h = pair(hs, 30, 5, 5, true);
        int before = h.index().rel().tie(hs[0], hs[1]);
        long enough = 1_000L * Diplomacy.GIFT_NOTICED / 1000;
        WorldView w = h.world().withGifts(List.of(new Gift(hs[0], hs[1], enough - 1)));
        assertTrue(made(WorldTurn.run(h.state(), w, h.config).events(), Pact.Kind.GOODWILL).isEmpty(),
                "a gift too small for the seat to notice does nothing");

        w = h.world().withGifts(List.of(new Gift(hs[0], hs[1], enough / 2), new Gift(hs[0], hs[1], enough / 2)));
        TurnResult r = WorldTurn.run(h.state(), w, h.config);
        List<Pact> goodwill = made(r.events(), Pact.Kind.GOODWILL);
        assertEquals(1, goodwill.size(), "two gifts in a season count together, once");
        assertTrue(goodwill.get(0).untilTurn() >= Hand.TURN + Diplomacy.GOODWILL_TURNS);
        assertTrue(r.next().pacts().stream().anyMatch(p -> p.kind() == Pact.Kind.GOODWILL));

        h.pacts.add(goodwill.get(0));
        assertEquals(before + Diplomacy.GOODWILL_STANDING, h.index().rel().tie(hs[0], hs[1]));
    }

    @Test
    void aGiftThatNeverCameTakesTheGoodwillBack() {
        HouseId[] hs = new HouseId[2];
        Hand h = pair(hs, 30, 5, 5, true);
        long enough = 1_000L * Diplomacy.GIFT_NOTICED / 1000;
        WorldView lost = h.world().withGifts(List.of(new Gift(hs[0], hs[1], -enough)));
        assertTrue(broken(WorldTurn.run(h.state(), lost, h.config).events(), Pact.Kind.GOODWILL).isEmpty(),
                "nothing stood to take back");

        h.pacts.add(new Pact(hs[0], hs[1], Pact.Kind.GOODWILL, Hand.TURN + Diplomacy.GOODWILL_TURNS, false));
        lost = h.world().withGifts(List.of(new Gift(hs[0], hs[1], -enough)));
        TurnResult r = WorldTurn.run(h.state(), lost, h.config);
        List<PactBroken> off = broken(r.events(), Pact.Kind.GOODWILL);
        assertEquals(1, off.size());
        assertEquals(hs[1], off.get(0).breaker(), "the seat that waited takes it back");
        assertTrue(r.next().pacts().stream().noneMatch(p -> p.kind() == Pact.Kind.GOODWILL));

        WorldView both = h.world().withGifts(List.of(new Gift(hs[0], hs[1], -enough), new Gift(hs[0], hs[1], enough)));
        r = WorldTurn.run(h.state(), both, h.config);
        assertTrue(broken(r.events(), Pact.Kind.GOODWILL).isEmpty(), "a gift that did come makes up for the one lost");
        assertTrue(r.next().pacts().stream().anyMatch(p -> p.kind() == Pact.Kind.GOODWILL));
    }

    @Test
    void goodwillLapsesWhenItsSeasonsRunOut() {
        HouseId[] hs = new HouseId[2];
        Hand h = pair(hs, 30, 5, 5, true);
        h.pacts.add(new Pact(hs[0], hs[1], Pact.Kind.GOODWILL, Hand.TURN + 1, false));
        assertTrue(WorldTurn.run(h.state(), h.world(), h.config).next().pacts().stream()
                .noneMatch(p -> p.kind() == Pact.Kind.GOODWILL));
    }

    @Test
    void aCoolRealmSendsAGiftAndTheCoinMoves() {
        int sent = 0;
        for (long seed = 1; seed <= 200; seed++) {
            HouseId[] hs = new HouseId[2];
            Hand h = pair(hs, 0, 9, 5, true);
            List<RealmEvent> ev = WorldTurn.run(h.state(), h.world(), config(seed)).events();
            List<Pact> goodwill = made(ev, Pact.Kind.GOODWILL);
            if (goodwill.isEmpty()) continue;
            sent++;
            TitheMoved coin = ev.stream().filter(TitheMoved.class::isInstance).map(e -> (TitheMoved) e).findFirst()
                    .orElseThrow();
            assertEquals(new TownId(2), coin.fromTown(), "the weaker gives");
            assertEquals(new TownId(1), coin.toTown());
            assertEquals(10_000L * Diplomacy.GIFT_PURSE / 1000, coin.copper());
        }
        assertTrue(sent > 0 && sent < 60, "about one season in ten: " + sent + " of 200");
    }

    @Test
    void wellDisposedRealmsSendNoGifts() {
        for (long seed = 1; seed <= 100; seed++) {
            HouseId[] hs = new HouseId[2];
            Hand h = pair(hs, Diplomacy.GIFT_BELOW + 5, 9, 5, true);
            assertTrue(made(WorldTurn.run(h.state(), h.world(), config(seed)).events(), Pact.Kind.GOODWILL).isEmpty());
        }
    }

    @Test
    void councilRespectsStandingAndAnExistingTreaty() {
        HouseId[] hs = new HouseId[2];
        Hand h = pair(hs, Diplomacy.TRADE_ASKED_AT - 1, 5, 5, true);
        assertFalse(new CouncilOptions(h.index(), hs[0], Optional.empty(), Optional.empty()).canTreat(hs[1]));
        h = pair(hs, Diplomacy.TRADE_ASKED_AT, 5, 5, true);
        assertTrue(new CouncilOptions(h.index(), hs[0], Optional.empty(), Optional.empty()).canTreat(hs[1]));
        h.pacts.add(new Pact(hs[0], hs[1], Pact.Kind.TRADE, Hand.TURN + 3, false));
        assertFalse(new CouncilOptions(h.index(), hs[0], Optional.empty(), Optional.empty()).canTreat(hs[1]));
    }

    @Test
    void oneEffectiveOrderPerDecision() {
        for (PlayerOrder.Kind a : PlayerOrder.Kind.values()) {
            assertTrue(CouncilOptions.conflicts(a, a));
            for (PlayerOrder.Kind b : PlayerOrder.Kind.values())
                assertEquals(CouncilOptions.conflicts(a, b), CouncilOptions.conflicts(b, a));
        }
        assertTrue(CouncilOptions.conflicts(PlayerOrder.Kind.DECLARE, PlayerOrder.Kind.HOLD_PEACE));
        assertTrue(CouncilOptions.conflicts(PlayerOrder.Kind.GRANT, PlayerOrder.Kind.REFUSE));
        assertTrue(CouncilOptions.conflicts(PlayerOrder.Kind.MARRY, PlayerOrder.Kind.ACCEPT));
        assertFalse(CouncilOptions.conflicts(PlayerOrder.Kind.TREAT, PlayerOrder.Kind.FABRICATE));
    }
}
