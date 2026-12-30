package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.court.Ask;
import com.cybersicilian.exile.rules.realm.court.Council;
import com.cybersicilian.exile.rules.realm.court.Docket;
import com.cybersicilian.exile.rules.realm.court.Office;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.DemandGranted;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.DemandRefused;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Drifted;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HoldingDrift;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Married;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.history.SyntheticTowns;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.GrudgeId;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.PlotId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Plot;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.step.Forecast;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.WorldView;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The court (realm.court, docs/realms.md R8, #1441): a ruling house's docket read from the records before the season
 * turns, the council's answers by its seats' leanings, and the orders they come to, which the world turn reads as a
 * player house's. A player realm left to its council grants its vassals' demands and weds its heirs; the forecast it
 * reads is the turn's own.
 */
class RealmCourtTest {
    private static final long[] SEEDS = {7, 2027};
    private static final int LANDS = 40;
    private static final int YEARS = 80;
    private static final int SEASONS = 40;
    private static final Tuning T = Tuning.DEFAULTS;
    private static final List<Council.Seat> PLAIN = List.of(new Council.Seat(Office.STEWARD, Set.of()),
            new Council.Seat(Office.CHANCELLOR, Set.of()));

    // --- the council alone, on asks laid by hand ---

    @Test
    void aStewardRemitsUnlessProudOrGreedy() {
        Ask fair = demand(60, 100);
        Ask strong = demand(85, 100);
        assertEquals(Optional.of(true), Council.alone(fair, Set.of(), T));
        assertEquals(Optional.of(true), Council.alone(fair, Set.of(TraitTag.GENEROUS), T));
        assertEquals(Optional.of(false), Council.alone(fair, Set.of(TraitTag.PROUD), T));
        assertEquals(Optional.of(false), Council.alone(fair, Set.of(TraitTag.GREEDY), T));
        assertEquals(Optional.of(true), Council.alone(strong, Set.of(TraitTag.PROUD), T), "80% of the liege's own wins");
    }

    @Test
    void aChancellorWedsAtTheHousesOwnBarAndAProudOneNeverBelowRank() {
        assertEquals(Optional.of(true), Council.alone(match(1, T.marryScore(), 2, 2), Set.of(), T));
        assertEquals(Optional.of(false), Council.alone(match(1, T.marryScore() - 1, 2, 2), Set.of(), T));
        assertEquals(Optional.of(false), Council.alone(match(1, 70, 2, 1), Set.of(TraitTag.PROUD), T));
        assertEquals(Optional.of(true), Council.alone(match(1, 70, 2, 1), Set.of(TraitTag.HUMBLE), T));
    }

    @Test
    void warAndGuardingAreNeverTheCouncilsAlone() {
        Ask press = new Ask.Press(new Forecast.Press(new Claim(new HouseId(1), new HoldingId(9), Claim.Kind.BLOOD, 3,
                0, Cause.GENESIS), new HouseId(2), 1000, 10));
        Ask sign = new Ask.Warning(new PlotId(4), Plot.Sign.WATCHER, 10, 12);
        assertEquals(Optional.empty(), Council.alone(press, Set.of(TraitTag.AMBITIOUS, TraitTag.CRUEL), T));
        assertEquals(Optional.empty(), Council.alone(sign, Set.of(TraitTag.CRAFTY), T));
        Docket d = new Docket(new HouseId(1), 10, List.of(press, sign));
        List<PlayerOrder> none = Council.orders(d, List.of(), List.of(), Set.of(TraitTag.PROUD), T);
        assertTrue(none.isEmpty(), "a proud ruler's empty council orders nothing: " + none);
        List<PlayerOrder> war = Council.orders(d, List.of(), List.of(new Council.Ruling(press.key(), true)), Set.of(), T);
        assertTrue(war.contains(new PlayerOrder(new HouseId(1), PlayerOrder.Kind.DECLARE, 9)), "players declared: " + war);
    }

    @Test
    void playersRulingsWinAndAnEmptySeatIsTheRulers() {
        Ask fair = demand(60, 100);
        Ask good = match(1, 60, 1, 1);
        Ask better = match(2, 80, 1, 1);
        Docket d = new Docket(new HouseId(1), 10, List.of(fair, better, good));
        List<PlayerOrder> council = Council.orders(d, List.of(), List.of(), Set.of(TraitTag.JUST), T);
        assertEquals(List.of(new PlayerOrder(new HouseId(1), PlayerOrder.Kind.GRANT, 50),
                new PlayerOrder(new HouseId(1), PlayerOrder.Kind.MARRY, 102)), council);
        List<Council.Ruling> said = List.of(new Council.Ruling(fair.key(), false), new Council.Ruling(good.key(), true));
        List<PlayerOrder> players = Council.orders(d, List.of(), said, Set.of(TraitTag.JUST), T);
        assertEquals(List.of(new PlayerOrder(new HouseId(1), PlayerOrder.Kind.MARRY, 101)), players);
        List<PlayerOrder> greedy = Council.orders(d, List.of(), List.of(), Set.of(TraitTag.GREEDY), T);
        assertFalse(greedy.stream().anyMatch(o -> o.kind() == PlayerOrder.Kind.GRANT), "a greedy ruler keeps the tithe");
        List<PlayerOrder> seated = Council.orders(d, List.of(new Council.Seat(Office.STEWARD, Set.of())), List.of(),
                Set.of(TraitTag.GREEDY), T);
        assertTrue(seated.stream().anyMatch(o -> o.kind() == PlayerOrder.Kind.GRANT), "a seated steward answers for it");
        Docket quiet = new Docket(new HouseId(1), 10, List.of());
        assertEquals(List.of(new PlayerOrder(new HouseId(1), PlayerOrder.Kind.GRANT, 0)),
                Council.orders(quiet, List.of(), List.of(), Set.of(), T), "a standing remit when no demand is foreseen");
        assertEquals("court:1:10:MARRY:101", Council.deed(10, players.get(0)));
    }

    // --- the court on seeded histories ---

    @Test
    void aSeatedStewardNeverRefusesAndTheChancellorWedsOnlyWhomTheRulesWould() {
        int granted = 0;
        int plainRefused = 0;
        int wed = 0;
        for (long seed : SEEDS) {
            RealmFixture.Setup f = RealmFixture.setup(seed, LANDS);
            History.Outcome o = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> { });
            List<HouseId> players = biggest(o.state(), o.world(), f.config());
            RealmState start = played(o.state(), players, f.config());
            Tally with = seasons(start, o.world(), f.config(), players, true);
            Tally plain = seasons(start, o.world(), f.config(), players, false);
            System.out.println("seed " + seed + ", players' houses " + players + ": with a council " + with
                    + "; with none " + plain);
            assertEquals(0, with.refused, "a steward who leans nowhere refused a demand");
            assertEquals(0, plain.wed, "a player house with no orders wed an heir");
            granted += with.granted;
            plainRefused += plain.refused;
            wed += with.wed;
        }
        assertTrue(granted + plainRefused >= 1, "no demand on a player's house in any run: the test proves nothing");
        System.out.println("granted " + granted + ", refused without a council " + plainRefused + ", wed " + wed);
    }

    @Test
    void theForecastDriftsAsTheTurnDoesAndItsTermsAddUp() {
        int seen = 0;
        int same = 0;
        for (long seed : SEEDS) {
            RealmFixture.Setup f = RealmFixture.setup(seed, LANDS);
            History.Outcome o = History.run(f.genesis(), f.world(), f.config(), YEARS, (r, w) -> { });
            RealmState s = o.state();
            Geo geo = Geo.of(o.world().lands());
            Index ix = new Index(s, o.world(), geo, f.config());
            Map<HoldingId, Forecast.Mood> moods = new HashMap<>();
            for (Holding v : s.holdings()) Forecast.mood(ix, v).ifPresent(m -> moods.put(v.id(), m));
            for (Forecast.Mood m : moods.values()) {
                int target = Math.max(-100, Math.min(100, m.why().values().stream().mapToInt(Integer::intValue).sum()));
                int old = m.vassal().opinion();
                int pct = f.config().tuning().opinionPct();
                assertEquals(Math.max(-100, Math.min(100, old + (target - old) * pct / 100)), m.opinion(),
                        "the terms of " + m.vassal().id() + " don't add up to its drift");
            }
            Map<HoldingId, Integer> drifted = new HashMap<>();
            for (RealmEvent e : WorldTurn.run(s, o.world(), f.config(), geo).events()) {
                if (e instanceof Drifted d) for (HoldingDrift h : d.holdings()) drifted.put(h.id(), h.opinion());
            }
            for (Forecast.Mood m : moods.values()) {
                seen++;
                if (drifted.getOrDefault(m.vassal().id(), m.vassal().opinion()) == m.opinion()) same++;
            }
            assertEquals(Docket.of(ix, players(s).get(0)), Docket.of(new Index(s, o.world(), geo, f.config()),
                    players(s).get(0)), "the same records gave another docket");
        }
        System.out.println("forecast drift matched the turn's for " + same + " of " + seen + " vassals");
        assertTrue(seen > 0 && same * 100 >= seen * 95, "the forecast missed the turn's drift: " + same + " of " + seen);
    }

    @Test
    void signsReachTheCourtWithoutThePlotter() {
        RealmFixture.Setup f = RealmFixture.setup(2027, LANDS);
        History.Outcome o = History.run(f.genesis(), f.world(), f.config(), 100, (r, w) -> { });
        HouseId player = players(o.state()).get(0);
        RealmState s = hunted(played(o.state(), List.of(player), f.config()), player);
        WorldView w = o.world();
        Geo geo = Geo.of(w.lands());
        int warned = 0;
        for (int i = 0; i < 10; i++) {
            TurnResult r = WorldTurn.run(s, w, f.config(), geo);
            w = SyntheticTowns.advance(w, r, f.config(), geo);
            s = r.next();
            Docket d = Docket.of(new Index(s, w, geo, f.config()), player);
            for (Plot p : s.plots()) {
                if (!p.against().equals(player) || p.struck() || p.sign().isEmpty()) continue;
                Optional<Ask> a = d.ask("warning:" + p.id().v());
                assertTrue(a.isPresent(), "a signed plot with no warning at court: " + p.id());
                Ask.Warning x = (Ask.Warning) a.get();
                assertEquals(p.sign().get(), x.sign());
                assertTrue(x.soonest() > x.signTurn(), "a warning that may strike the season it came");
                warned++;
            }
        }
        System.out.println("warnings at court: " + warned);
        assertTrue(warned >= 1, "no plot on the player's house signed in ten seasons");
    }

    // --- helpers ---

    private record Tally(int granted, int refused, int wed) {
    }

    /** Seasons of play with the players' houses' orders from their council (seated stewards and chancellors who
     * lean nowhere), or with no orders at all. */
    private static Tally seasons(RealmState start, WorldView w0, TurnConfig c, List<HouseId> players, boolean council) {
        Geo geo = Geo.of(w0.lands());
        RealmState s = start;
        WorldView w = w0;
        int granted = 0;
        int refused = 0;
        int wed = 0;
        for (int i = 0; i < SEASONS; i++) {
            Index ix = new Index(s, w, geo, c);
            List<PlayerOrder> orders = new ArrayList<>();
            for (HouseId h : players) {
                if (!council || !ix.house(h).living()) continue;
                List<PlayerOrder> mine = Council.orders(ix, Docket.of(ix, h), PLAIN, List.of());
                for (PlayerOrder od : mine) {
                    if (od.kind() != PlayerOrder.Kind.MARRY) continue;
                    Person p = ix.person(new PersonId(od.target()));
                    assertTrue(p != null && p.alive() && ix.adult(p) && !ix.house(p.house()).player()
                            && p.spouse().map(ix::person).map(x -> !x.alive()).orElse(true), "an unfit match: " + od);
                }
                orders.addAll(mine);
            }
            orders.sort(Comparator.comparing(PlayerOrder::house).thenComparingInt(PlayerOrder::target));
            WorldView in = new WorldView(w.lands(), w.towns(), w.ties(), w.fought(), w.shocks(), orders);
            TurnResult r = WorldTurn.run(s, in, c, geo);
            Index after = new Index(r.next(), in, geo, c);
            for (RealmEvent e : r.events()) {
                if (e instanceof DemandGranted g && heldBy(ix, after, g.liege(), players)) granted++;
                if (e instanceof DemandRefused n && heldBy(ix, after, n.liege(), players)) refused++;
                if (e instanceof Married m && (ofPlayers(after, m.a(), players) || ofPlayers(after, m.b(), players))) wed++;
            }
            w = SyntheticTowns.advance(in, r, c, geo);
            s = r.next();
        }
        return new Tally(granted, refused, wed);
    }

    /** Held by one of the players' houses before the season and after it (so not passed to another house on the way). */
    private static boolean heldBy(Index before, Index after, HoldingId id, List<HouseId> players) {
        Optional<HouseId> a = Optional.ofNullable(before.holding(id)).flatMap(before::houseOf);
        Optional<HouseId> b = Optional.ofNullable(after.holding(id)).flatMap(after::houseOf);
        return a.isPresent() && a.equals(b) && players.contains(a.get());
    }

    private static boolean ofPlayers(Index ix, PersonId id, List<HouseId> players) {
        Person p = ix.person(id);
        return p != null && players.contains(p.house());
    }

    /** The two ruling houses with the most vassals held by others: the likeliest to face a faction. */
    private static List<HouseId> biggest(RealmState s, WorldView w, TurnConfig c) {
        Index ix = new Index(s, w, Geo.of(w.lands()), c);
        Map<HouseId, Integer> count = new HashMap<>();
        for (Holding v : s.holdings()) {
            if (v.liege().isEmpty() || v.holder().isEmpty()) continue;
            Holding l = ix.holding(v.liege().get());
            if (l.holder().isPresent() && !l.holder().equals(v.holder())) ix.houseOf(l).ifPresent(h -> count.merge(h, 1, Integer::sum));
        }
        return players(s).stream().filter(count::containsKey)
                .sorted(Comparator.comparingInt((HouseId h) -> -count.get(h)).thenComparing(h -> h)).limit(2).toList();
    }

    /** Living houses with a living member, in id order. */
    private static List<HouseId> players(RealmState s) {
        return s.houses().stream().filter(House::living)
                .filter(h -> s.people().stream().anyMatch(p -> p.alive() && p.house().equals(h.id())))
                .map(House::id).toList();
    }

    /** The same records with {@code players}' houses made players', each taxing its vassals at three times fair. */
    private static RealmState played(RealmState s, List<HouseId> players, TurnConfig c) {
        List<House> houses = s.houses().stream().map(h -> !players.contains(h.id()) ? h : new House(h.id(), h.culture(),
                h.nameKey(), h.bannerSeed(), true, h.foundedTurn(), h.endedTurn())).toList();
        Map<Integer, HouseId> house = new HashMap<>();
        s.people().forEach(p -> house.put(p.id().v(), p.house()));
        Map<Integer, Holding> byId = new HashMap<>();
        s.holdings().forEach(h -> byId.put(h.id().v(), h));
        List<Holding> holdings = s.holdings().stream().map(v -> {
            Holding l = v.liege().map(x -> byId.get(x.v())).orElse(null);
            HouseId lh = l == null ? null : l.holder().map(p -> house.get(p.v())).orElse(null);
            return lh == null || !players.contains(lh) ? v : v.withRate(3 * c.culture(v.culture()).fairTithe());
        }).toList();
        return new RealmState(s.version(), s.turn(), s.nextId(), holdings, houses, s.people(), s.lineages(), s.claims(),
                s.grudges(), s.wars(), s.pacts(), s.pending(), s.artifacts(), s.sites(), s.beasts(), s.plots(),
                s.deJure()).checkSorted();
    }

    /** Every other living house hot against {@code player}, each with a murder plot on it already under way. */
    private static RealmState hunted(RealmState s, HouseId player) {
        List<Grudge> grudges = new ArrayList<>(s.grudges());
        List<Plot> plots = new ArrayList<>(s.plots());
        Plot.Method[] ways = Plot.Method.values();
        int next = s.nextId();
        for (House h : s.houses()) {
            if (!h.living() || h.id().equals(player)) continue;
            Optional<Person> plotter = s.people().stream().filter(p -> p.alive() && p.house().equals(h.id())).findFirst();
            if (plotter.isEmpty()) continue;
            grudges.add(new Grudge(new GrudgeId(next++), h.id(), player, Grudge.Tag.KIN_SLAIN, 95, Optional.empty(),
                    s.turn(), Cause.GENESIS));
            plots.add(new Plot(new PlotId(next++), Plot.Kind.MURDER, ways[plots.size() % 3], Plot.Motive.GRUDGE,
                    plotter.get().id(), h.id(), player, Optional.empty(), Optional.empty(), s.turn(),
                    s.turn() + 2 + plots.size() % 3, Optional.empty(), 0, 0, Cause.GENESIS));
        }
        return new RealmState(s.version(), s.turn(), next, s.holdings(), s.houses(), s.people(), s.lineages(),
                s.claims(), grudges, s.wars(), s.pacts(), s.pending(), s.artifacts(), s.sites(), s.beasts(), plots,
                s.deJure()).checkSorted();
    }

    @Test
    void oneHouseCannotGrantTwiceOrOverruleAPlayersRefusal() {
        Ask one = demand(60, 100);
        Ask two = demand(51, 90, 100);
        HouseId house = new HouseId(1);
        var d = new Docket(house, 10, List.of(one, two));
        assertEquals(List.of(new PlayerOrder(house, PlayerOrder.Kind.GRANT, 50)),
                Council.orders(d, List.of(), List.of(), Set.of(), T));
        assertEquals(List.of(new PlayerOrder(house, PlayerOrder.Kind.GRANT, 51)),
                Council.orders(d, List.of(), List.of(new Council.Ruling(two.key(), true)), Set.of(), T));
        assertTrue(Council.orders(d, List.of(), List.of(new Council.Ruling(two.key(), false)), Set.of(), T).isEmpty());
    }

    private static Ask demand(long power, long own) {
        return demand(50, power, own);
    }

    private static Ask demand(int id, long power, long own) {
        Holding liege = new Holding(new HoldingId(id), Rank.DUCHY, List.of(), Optional.empty(),
                Optional.of(new PersonId(5)), new CultureId("settler"), 0, 0, 100, 100, false, 0);
        return new Ask.Demand(new Forecast.Faction(liege, Grudge.Tag.TAXED, List.of(), power, own));
    }

    private static Ask match(int n, int score, int heirRank, int withRank) {
        return new Ask.Match(new Forecast.Match(person(10 + n, 1), person(100 + n, 2), score, heirRank, withRank));
    }

    private static Person person(int id, int house) {
        return new Person(new PersonId(id), new HouseId(house), "Name" + id, 1, 0, 0, Person.Sex.FEMALE,
                Optional.empty(), Optional.empty(), Optional.empty(), Set.of(), List.of(), Optional.empty());
    }
}
