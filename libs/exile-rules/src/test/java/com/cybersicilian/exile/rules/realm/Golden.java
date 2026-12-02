package com.cybersicilian.exile.rules.realm;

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
import com.cybersicilian.exile.rules.realm.model.PendingSiege;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.SuccessionLaw;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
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
        FEATURED_40, FEATURED_90, PLAIN_40, HEIRS_48, LIVE_48, LIVE_HEIRS_40;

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
            json(m);
            b.append('\n');
        }

        String text() {
            return b.toString();
        }

        private void json(Object o) {
            if (o instanceof Map<?, ?> m) {
                b.append('{');
                String sep = "";
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    b.append(sep);
                    string((String) e.getKey());
                    b.append(':');
                    json(e.getValue());
                    sep = ",";
                }
                b.append('}');
            } else if (o instanceof List<?> l) {
                b.append('[');
                String sep = "";
                for (Object x : l) {
                    b.append(sep);
                    json(x);
                    sep = ",";
                }
                b.append(']');
            } else if (o instanceof String s) {
                string(s);
            } else {
                b.append(o);
            }
        }

        private void string(String s) {
            b.append('"');
            for (int i = 0; i < s.length(); i++) {
                char ch = s.charAt(i);
                if (ch == '"' || ch == '\\') b.append('\\').append(ch);
                else if (ch < ' ') b.append(String.format("\\u%04x", (int) ch));
                else b.append(ch);
            }
            b.append('"');
        }
    }
}
