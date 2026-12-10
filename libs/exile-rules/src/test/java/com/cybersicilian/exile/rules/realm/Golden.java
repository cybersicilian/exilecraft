package com.cybersicilian.exile.rules.realm;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.codec.RealmCodec;
import com.cybersicilian.exile.rules.realm.codec.Tree;
import com.cybersicilian.exile.rules.realm.history.Genesis;
import com.cybersicilian.exile.rules.realm.history.History;
import com.cybersicilian.exile.rules.realm.history.Shocks;
import com.cybersicilian.exile.rules.realm.history.SyntheticTowns;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.PendingSiege;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.SuccessionLaw;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.CompanyView;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.Shock;
import com.cybersicilian.exile.rules.realm.world.SiegeOutcome;
import com.cybersicilian.exile.rules.realm.world.TieView;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.realm.world.WorldView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The golden histories the Rust port (libs/exile-sim/rules, #1754) is held to, as JSON lines in {@link Tree}'s form.
 * The first line is the start (config, state, world, and the quotas and founders a history's was made from); then one
 * line a turn: its events, with the next state and the towns they left every {@link #SNAPSHOT} turns and at the end. A
 * <i>live</i> golden starts mid-history with players in it (houses, orders, sieges on-screen, chartered towns) and
 * gives each turn's world as input, so the branches a history alone never takes are held too.
 */
final class Golden {
    static final int SNAPSHOT = 40;
    private static final int STEP = 60;
    /** Hops between founding seats, as {@link FeaturedFixture} seats them. */
    private static final int GAP = 3;

    private Golden() {
    }

    enum Case {
        FEATURED_40, FEATURED_90, PLAIN_40, HEIRS_48, LIVE_48, LIVE_HEIRS_40, COURT_40;

        String file() {
            return name().toLowerCase(Locale.ROOT) + ".jsonl.gz";
        }

        String render() {
            return switch (this) {
                case FEATURED_40 -> history(featured(11, 40, false), 300);
                case FEATURED_90 -> history(featured(29, 90, false), 100);
                case PLAIN_40 -> history(plain(7, 40), 300);
                case HEIRS_48 -> history(featured(5, 48, true), 300);
                case LIVE_48 -> live(featured(18, 48, false).setup(), 80, 240);
                case LIVE_HEIRS_40 -> live(featured(23, 40, true).setup(), 60, 240);
                case COURT_40 -> court(featured(31, 40, false).setup(), 60, 160);
            };
        }
    }

    /** A world at genesis, with what it was made from: its founders, and the quotas that seated them (or none). */
    private record Start(RealmFixture.Setup setup, List<Genesis.Quota> quotas, List<Genesis.Founder> founders) {
    }

    private static Start plain(long seed, int lands) {
        return new Start(RealmFixture.setup(seed, lands), List.of(), RealmFixture.founders(RealmFixture.points(seed, lands)));
    }

    private static Start featured(long seed, int count, boolean odd) {
        RealmFixture.Setup f = FeaturedFixture.setup(seed, count);
        TurnConfig c = odd ? odd(f.config()) : f.config();
        List<Genesis.Quota> quotas = FeaturedFixture.quotas(RealmFixture.points(seed, count));
        List<Genesis.Founder> founders = Genesis.seats(f.lands(), quotas, c, GAP);
        RealmState g = Genesis.build(f.lands(), founders, c);
        return new Start(new RealmFixture.Setup(f.lands(), c, g, Genesis.world(f.lands(), g, c)), quotas, founders);
    }

    /** What the fixture's peoples leave out: a partition law, a people with no leanings of its own and no materials. */
    private static TurnConfig odd(TurnConfig c) {
        SortedMap<CultureId, Culture> m = new TreeMap<>(c.cultures());
        m.computeIfPresent(RealmFixture.SETTLER, (k, s) -> with(s, SuccessionLaw.PARTITION, s.rulerTraitWeights(), s.materials()));
        m.computeIfPresent(RealmFixture.GLEANING, (k, g) -> with(g, g.law(), new TreeMap<>(), List.of()));
        return new TurnConfig(c.version(), c.seed(), m, c.tuning(), c.beasts());
    }

    private static Culture with(Culture c, SuccessionLaw law, SortedMap<TraitTag, Integer> weights, List<String> materials) {
        return new Culture(c.id(), law, c.fairTithe(), c.levyShare(), c.baseline(), c.aggression(), c.conquest(), c.sacks(),
                c.claimMemory(), c.grudgeDecay(), c.maxWarTurns(), c.fertility(), c.maxChildren(), c.landed(), c.marriesWith(),
                c.alwaysHostile(), c.prefers(), weights, c.names(), materials, c.settlesBy());
    }

    private static String history(Start start, int years) {
        RealmFixture.Setup f = start.setup();
        Writer out = new Writer(f.config(), f.genesis(), f.world(), start);
        int turns = years * 4;
        Geo geo = Geo.of(f.lands());
        History.run(f.genesis(), f.world(), f.config(), years, (r, w) -> {
            boolean snap = (r.baseTurn() + 1) % SNAPSHOT == 0 || r.baseTurn() == turns - 1;
            out.turn(r, null, snap ? SyntheticTowns.advance(w, r, f.config(), geo) : null);
        });
        return out.text();
    }

    private static String live(RealmFixture.Setup f, int before, int turns) {
        TurnConfig c = f.config();
        Geo geo = Geo.of(f.lands());
        History.Outcome o = History.run(f.genesis(), f.world(), c, before, (r, w) -> { });
        RealmState s = played(o.state(), o.world(), c, geo);
        WorldView w = o.world();
        Writer out = new Writer(c, s, w, null);
        for (int i = 0; i < turns; i++) {
            w = input(w, s, c, geo);
            TurnResult r = WorldTurn.run(s, w, c, geo);
            boolean snap = (i + 1) % SNAPSHOT == 0 || i == turns - 1;
            WorldView next = SyntheticTowns.advance(w, r, c, geo);
            out.turn(r, w, snap ? next : null);
            w = next;
            s = r.next();
        }
        return out.text();
    }

    /** Two of the realms become players', and every fifth holding is chartered. */
    private static RealmState played(RealmState s, WorldView w, TurnConfig c, Geo geo) {
        Index ix = new Index(s, w, geo, c);
        List<HouseId> ruling = ix.tops().stream().flatMap(t -> ix.houseOf(t).stream()).distinct().toList();
        Set<HouseId> players = new HashSet<>(List.of(ruling.get(0), ruling.get(ruling.size() / 2)));
        List<House> houses = s.houses().stream().map(h -> !players.contains(h.id()) ? h : new House(h.id(), h.culture(),
                h.nameKey(), h.bannerSeed(), true, h.foundedTurn(), h.endedTurn())).toList();
        List<Holding> holdings = s.holdings().stream().map(h -> h.id().v() % 5 != 0 ? h : new Holding(h.id(), h.rank(),
                h.lands(), h.liege(), h.holder(), h.culture(), h.opinion(), h.lowSeasons(), h.titheRatePermille(),
                h.legitimacy(), true, h.outgrowSeasons())).toList();
        return new RealmState(s.version(), s.turn(), s.nextId(), holdings, houses, s.people(), s.lineages(), s.claims(),
                s.grudges(), s.wars(), s.pacts(), s.pending(), s.artifacts(), s.sites(), s.beasts(), s.plots(), s.deJure());
    }

    /** A season's world with players in it, by the dice. */
    private static WorldView input(WorldView w, RealmState s, TurnConfig c, Geo geo) {
        long seed = c.seed();
        int turn = s.turn();
        Index ix = new Index(s, w, geo, c);
        Set<LandId> home = new HashSet<>();
        List<PlayerOrder> orders = new ArrayList<>();
        for (House h : s.houses()) {
            if (!h.player()) continue;
            ix.realm(h.id()).map(ix::seat).ifPresent(home::add);
            PlayerOrder.Kind k = PlayerOrder.Kind.values()[Dice.pick(seed, turn, STEP, h.id().v(), 1, 5)];
            int target = switch (k) {
                case MARRY -> match(ix, s, h, seed, turn);
                case DECLARE -> s.holdings().get(Dice.pick(seed, turn, STEP, h.id().v(), 2, s.holdings().size())).id().v();
                default -> 0;
            };
            orders.add(new PlayerOrder(h.id(), k, target));
        }
        List<TownView> towns = w.towns().stream().map(t -> new TownView(t.id(), t.land(), t.rank(), t.population(),
                t.treasuryCopper(), t.incomeCopper(), t.fedPermille(), t.moodPermille(), t.guards(), t.walls(),
                t.stockDays(), home.contains(t.land()), t.id().v() % 3 == 0)).toList();
        List<SiegeOutcome> fought = new ArrayList<>();
        for (PendingSiege p : s.pending()) {
            double roll = Dice.roll(seed, turn, STEP, p.war().v(), 3);
            if (roll < 0.5) fought.add(new SiegeOutcome(p.war(), p.town(), roll < 0.3));
        }
        List<Shock> shocks = new ArrayList<>(w.shocks());
        if (turn % 37 == 0) shocks.add(Shocks.starfall(w.lands(), 400));
        if (turn % 23 == 0) shocks.add(new Shock(Shock.Kind.FAMINE, List.of(w.lands().get(turn % w.lands().size()).id()), 100));
        List<TieView> ties = turn % 30 != 0 ? w.ties() : w.ties().stream().map(t -> Dice.roll(seed, turn, STEP, t.a().v(), 5) < 0.5
                ? t : new TieView(t.a(), t.b(), -90)).toList();
        return new WorldView(w.lands(), towns, ties, fought, shocks, orders);
    }

    /**
     * A <i>court</i> golden (docs/plans/ck3-layer.md): players' companies come into a running history. One house charters
     * wild land, takes in a lone character, hands its barony to a new leader, then takes an heir law (#2317), so its
     * titles stay with their holder until that character is deleted and the named heir takes them; another disbands into
     * lone characters, and one of them is deleted too. Every player house gives an order a season by the dice, the
     * court's own kinds among them: oaths, a seated character open to the matches NPC houses offer, an heir abducted
     * and a signed plot exposed (#2315).
     */
    private static String court(RealmFixture.Setup f, int before, int turns) {
        TurnConfig c = f.config();
        Geo geo = Geo.of(f.lands());
        History.Outcome o = History.run(f.genesis(), f.world(), c, before, (r, w) -> { });
        RealmState s = o.state();
        WorldView w = o.world();
        Index ix0 = new Index(s, w, geo, c);
        LandId wild = f.lands().stream().map(l -> l.id()).filter(l -> ix0.barony(l).isEmpty()).findFirst()
                .orElse(f.lands().get(0).id());
        LandId held = s.holdings().stream().filter(h -> !h.lands().isEmpty()).findFirst().orElseThrow().lands().get(0);
        Writer out = new Writer(c, s, w, null);
        for (int i = 0; i < turns; i++) {
            w = courtInput(w, s, c, geo, i, wild, held);
            TurnResult r = WorldTurn.run(s, w, c, geo);
            boolean snap = (i + 1) % SNAPSHOT == 0 || i == turns - 1;
            WorldView next = SyntheticTowns.advance(w, r, c, geo);
            out.turn(r, w, snap ? next : null);
            w = next;
            s = r.next();
        }
        return out.text();
    }

    private static String who(int n) {
        return "00000000-0000-4000-8000-00000000000" + n;
    }

    private static CompanyView.Member member(int n, boolean leader) {
        return new CompanyView.Member(who(n), n % 2 == 0 ? Person.Sex.FEMALE : Person.Sex.MALE, leader);
    }

    /** The court golden's season: its roster of companies by the season, and an order for each player house. */
    private static WorldView courtInput(WorldView w, RealmState s, TurnConfig c, Geo geo, int i, LandId wild,
                                        LandId held) {
        List<CompanyView> companies = new ArrayList<>();
        List<CompanyView.Member> first = new ArrayList<>(List.of(member(2, i >= 40)));
        if (i < 120) first.add(0, member(1, i < 40));
        if (i >= 20) first.add(member(3, false));
        boolean heir = i >= 30;
        companies.add(new CompanyView("house-1", Optional.of(wild), first,
                heir ? CompanyView.Law.HEIR : CompanyView.Law.LEADER, heir ? Optional.of(who(3)) : Optional.empty()));
        if (i < 20) companies.add(new CompanyView("c:" + who(3), Optional.empty(), List.of(member(3, true))));
        if (i < 100) {
            companies.add(new CompanyView("house-2", Optional.of(held), List.of(member(4, i < 60), member(5, i >= 60))));
        } else {
            companies.add(new CompanyView("c:" + who(4), Optional.empty(), List.of(member(4, true))));
            if (i < 140) companies.add(new CompanyView("c:" + who(5), Optional.empty(), List.of(member(5, true))));
        }
        companies.sort(java.util.Comparator.comparing(CompanyView::company));
        long seed = c.seed();
        int turn = s.turn();
        Index ix = new Index(s, w, geo, c);
        List<PlayerOrder> orders = new ArrayList<>();
        for (House h : s.houses()) {
            if (!h.player() || !h.living()) continue;
            PlayerOrder.Kind[] kinds = {PlayerOrder.Kind.FABRICATE, PlayerOrder.Kind.SCHEME, PlayerOrder.Kind.STEAL,
                    PlayerOrder.Kind.DECLARE, PlayerOrder.Kind.MARRY, PlayerOrder.Kind.FABRICATE,
                    PlayerOrder.Kind.SWEAR, PlayerOrder.Kind.ACCEPT, PlayerOrder.Kind.ACCEPT, PlayerOrder.Kind.ABDUCT,
                    PlayerOrder.Kind.EXPOSE};
            PlayerOrder.Kind k = kinds[Dice.pick(seed, turn, STEP, h.id().v(), 7, kinds.length)];
            int target = switch (k) {
                case FABRICATE -> near(ix, s, h, seed, turn, i == 0 ? held : wild);
                case SCHEME -> victim(ix, s, h, seed, turn);
                case STEAL -> s.artifacts().isEmpty() ? 0
                        : s.artifacts().get(Dice.pick(seed, turn, STEP, h.id().v(), 8, s.artifacts().size())).id().v();
                case DECLARE -> s.claims().stream().filter(cl -> cl.house().equals(h.id())).map(cl -> cl.on().v())
                        .findFirst().orElse(0);
                case MARRY -> match(ix, s, h, seed, turn);
                case SWEAR -> liege(ix, h, companies.stream().filter(cv -> s.companies().stream().anyMatch(ch ->
                        ch.company().equals(cv.company()) && ch.house().equals(h.id()))).findFirst()
                        .flatMap(CompanyView::seat).orElse(held));
                case ACCEPT -> s.seats().stream().map(Seat::person).filter(p -> ix.person(p) != null
                        && ix.person(p).house().equals(h.id())).findFirst().map(PersonId::v).orElse(0);
                case ABDUCT -> heir(ix, s, h, seed, turn);
                case EXPOSE -> s.plots().stream().filter(pl -> pl.against().equals(h.id()) && pl.signed())
                        .findFirst().map(pl -> pl.id().v()).orElse(0);
                default -> 0;
            };
            orders.add(new PlayerOrder(h.id(), k, target));
        }
        return new WorldView(w.lands(), w.towns(), w.ties(), List.of(), w.shocks(), orders, companies);
    }

    /** A titled person's child of an NPC house who holds nothing, to abduct (#2315). */
    private static int heir(Index ix, RealmState s, House h, long seed, int turn) {
        List<Person> in = s.people().stream().filter(p -> p.alive() && !p.house().equals(h.id())
                && !ix.house(p.house()).player() && ix.heldBy(p.id()).isEmpty()
                && java.util.stream.Stream.of(p.father(), p.mother()).flatMap(Optional::stream)
                .anyMatch(q -> !ix.heldBy(q).isEmpty())).toList();
        return in.isEmpty() ? 0 : in.get(Dice.pick(seed, turn, STEP, h.id().v(), 10, in.size())).id().v();
    }

    /** A holding within reach of the house's realm, or of {@code fallback} for a house without land. */
    private static int near(Index ix, RealmState s, House h, long seed, int turn, LandId fallback) {
        LandId home = ix.realm(h.id()).map(ix::seat).orElse(fallback);
        List<Holding> in = s.holdings().stream().filter(g -> ix.geo.hops(home, ix.seat(g)) <= 2).toList();
        return in.isEmpty() ? 0 : in.get(Dice.pick(seed, turn, STEP, h.id().v(), 9, in.size())).id().v();
    }

    /**
     * Whom the house swears to: a landed house the nearest greater realm (so the oath is taken), a landless one the
     * realm its seat town stands in (so the barony under the town may be granted).
     */
    private static int liege(Index ix, House h, LandId seat) {
        Optional<Holding> own = ix.realm(h.id());
        if (own.isEmpty()) return ix.barony(seat).map(b -> ix.top(b).id().v()).orElse(0);
        LandId home = ix.seat(own.get());
        return ix.tops().stream().filter(t -> t.rank().compareTo(own.get().rank()) > 0)
                .filter(t -> !ix.houseOf(t).equals(Optional.of(h.id())))
                .min(java.util.Comparator.comparingInt((Holding t) -> ix.geo.hops(home, ix.seat(t)))
                        .thenComparing(Holding::id))
                .map(t -> t.id().v()).orElse(0);
    }

    /** The holder of something the house claims, else anyone of another house. */
    private static int victim(Index ix, RealmState s, House h, long seed, int turn) {
        for (var cl : s.claims()) {
            Holding g = cl.house().equals(h.id()) ? ix.holding(cl.on()) : null;
            if (g != null && g.holder().isPresent()) return g.holder().get().v();
        }
        List<Person> others = s.people().stream().filter(p -> p.alive() && !p.house().equals(h.id())).toList();
        return others.isEmpty() ? 0 : others.get(Dice.pick(seed, turn, STEP, h.id().v(), 10, others.size())).id().v();
    }

    /** Someone a player's heir might wed. */
    private static int match(Index ix, RealmState s, House h, long seed, int turn) {
        List<Person> free = s.people().stream().filter(p -> p.alive() && ix.adult(p) && !p.house().equals(h.id())
                && ix.culture(ix.house(p.house()).culture()).landed() && p.spouse().isEmpty()).toList();
        return free.isEmpty() ? 0 : free.get(Dice.pick(seed, turn, STEP, h.id().v(), 4, free.size())).id().v();
    }

    /** JSON lines. */
    private static final class Writer {
        private final StringBuilder b = new StringBuilder();

        Writer(TurnConfig c, RealmState s, WorldView w, Start start) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("config", RealmCodec.encode(c));
            m.put("state", RealmCodec.encode(s));
            m.put("world", RealmCodec.encode(w));
            if (start != null) {
                m.put("quotas", start.quotas().stream().map(Writer::quota).toList());
                m.put("founders", Tree.encode(start.founders()));
            }
            line(m);
        }

        /** A quota with its homeland in order: the record's own set has none. */
        private static Map<String, Object> quota(Genesis.Quota q) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("people", Tree.encode(q.people()));
            m.put("houses", q.houses());
            m.put("homeland", Tree.encode(q.homeland().stream().sorted().toList()));
            return m;
        }

        void turn(TurnResult r, WorldView input, WorldView after) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("turn", r.baseTurn());
            if (input != null) m.put("input", bare(input));
            m.put("events", Tree.encode(r.events()));
            if (after != null) {
                m.put("next", RealmCodec.encode(r.next()));
                m.put("after", bare(after));
            }
            line(m);
        }

        /** A world without its lands, which never change. */
        private static Map<String, Object> bare(WorldView w) {
            Map<String, Object> m = new LinkedHashMap<>(RealmCodec.encode(w));
            m.put("lands", List.of());
            return m;
        }

        private void line(Map<String, Object> m) {
            b.append(Json.write(m)).append('\n');
        }

        String text() {
            return b.toString();
        }
    }
}
