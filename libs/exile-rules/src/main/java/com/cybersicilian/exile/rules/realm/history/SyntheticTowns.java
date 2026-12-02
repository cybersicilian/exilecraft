package com.cybersicilian.exile.rules.realm.history;

import com.cybersicilian.exile.rules.realm.TurnConfig;
import com.cybersicilian.exile.rules.realm.TurnResult;
import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Relations;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.Shock;
import com.cybersicilian.exile.rules.realm.world.TieView;
import com.cybersicilian.exile.rules.realm.world.TownRank;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.realm.world.WorldView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * A stand-in for Commons and Legends between history turns: it applies the turn's town-facing events (tithes, loot,
 * tribute, the dead of sieges and beasts' raids, razings, new hamlets, last season's floods), grows towns toward their land's capacity, rolls
 * famines, takes the next season's plagues and floods from {@link Shocks}, and drifts town ties (kin realms warm,
 * enemies cool). Pure and seeded, like the turn itself.
 */
public final class SyntheticTowns {
    private static final int STEP = 31;
    /** Share of a flooded town's people drowned or gone, and of its stores washed away, percent. */
    private static final int FLOOD_DEAD = 10;
    private static final int FLOOD_LOSS = 25;

    private SyntheticTowns() {
    }

    public static WorldView advance(WorldView w, TurnResult r, TurnConfig c, Geo geo) {
        int turn = r.baseTurn();
        long seed = c.seed();
        Map<Integer, long[]> money = new HashMap<>();
        Map<Integer, Integer> dead = new HashMap<>();
        List<Integer> razed = new ArrayList<>();
        List<LandId> founded = new ArrayList<>();
        for (RealmEvent e : r.events()) {
            switch (e) {
                case TitheMoved t -> move(money, t.fromTown(), Optional.of(t.toTown()), t.copper());
                case SiegeSettled s -> {
                    move(money, s.town(), s.lootTo(), s.lootCopper());
                    dead.merge(s.town().v(), s.dead(), Integer::sum);
                    if (s.outcome() == Outcome.RAZED) razed.add(s.town().v());
                }
                case PeaceMade p -> p.tributeFrom().ifPresent(f -> move(money, f, p.tributeTo(), p.tributeCopper()));
                case HamletFounded f -> founded.add(f.land());
                case BeastRaided b -> {
                    dead.merge(b.town().v(), b.dead(), Integer::sum);
                    if (b.razed()) razed.add(b.town().v());
                }
                default -> { }
            }
        }
        Map<Integer, Integer> landPop = new HashMap<>();
        for (TownView t : w.towns()) landPop.merge(t.land().v(), t.population(), Integer::sum);
        List<TownView> towns = new ArrayList<>();
        int nextTown = w.towns().stream().mapToInt(t -> t.id().v()).max().orElse(0) + 1;
        for (TownView t : w.towns()) {
            if (razed.contains(t.id().v())) continue;
            Land land = geo.land(t.land());
            long[] m = money.getOrDefault(t.id().v(), new long[1]);
            int pop = Math.max(1, t.population() - dead.getOrDefault(t.id().v(), 0));
            long treasury = t.treasuryCopper();
            if (flooded(w, t.land())) {
                pop = Math.max(1, pop - pop * FLOOD_DEAD / 100);
                treasury -= treasury * FLOOD_LOSS / 100;
            }
            int room = land.capacity() - landPop.getOrDefault(land.id().v(), 0);
            double roll = Dice.roll(seed, turn, STEP, t.id().v(), 1);
            if (room > 0 && roll < 0.35) pop += 1 + (pop > 12 && roll < 0.1 ? 1 : 0);
            else if (room < 0 || roll > 0.985) pop = Math.max(1, pop - 1);
            towns.add(town(t.id(), t.land(), pop, treasury + m[0] + t.incomeCopper() / 2,
                    famine(seed, turn, land.id()), t.player(), t.nearPlayers()));
        }
        for (LandId l : founded) towns.add(town(new TownId(nextTown++), l, 4, 0, 950, false, false));
        return w.withTowns(towns, ties(w, r.next(), towns, c, geo, seed, turn))
                .withShocks(Shocks.season(seed, turn, w.lands()));
    }

    /** A flood ran through this land last season (Shocks). */
    private static boolean flooded(WorldView w, LandId land) {
        return w.shocks().stream().anyMatch(s -> s.kind() == Shock.Kind.FLOOD && s.covers(land));
    }

    private static void move(Map<Integer, long[]> money, TownId from, Optional<TownId> to, long copper) {
        if (to.isEmpty() || copper <= 0) return;
        money.computeIfAbsent(from.v(), k -> new long[1])[0] -= copper;
        money.computeIfAbsent(to.get().v(), k -> new long[1])[0] += copper;
    }

    /** A town's ledger from its people: income, guards, walls and rank all follow population. */
    public static TownView town(TownId id, LandId land, int pop, long treasury, int fed, boolean player, boolean near) {
        TownRank rank = pop >= 30 ? TownRank.CITY : pop >= 15 ? TownRank.TOWN : pop >= 6 ? TownRank.VILLAGE
                : TownRank.HAMLET;
        int mood = Math.max(200, Math.min(1000, 600 + (fed - 800) / 2));
        return new TownView(id, land, rank, pop, treasury, pop * 40L, fed, mood, pop / 6, rank.ordinal(),
                fed >= 800 ? 10 : 3, player, near);
    }

    private static int famine(long seed, int turn, LandId land) {
        double roll = Dice.roll(seed, turn / 4, STEP, land.v(), 2);
        return roll < 0.03 ? 450 : 950;
    }

    /** Ties between towns on the same or neighbouring land drift toward kinship, enmity or a mild default. */
    static List<TieView> ties(WorldView w, RealmState s, List<TownView> towns, TurnConfig c, Geo geo, long seed,
                              int turn) {
        Index ix = new Index(s, w.withTowns(towns, List.of()), geo, c);
        Relations rel = ix.rel();
        Map<Long, Integer> old = new HashMap<>();
        for (TieView t : w.ties()) old.put(pair(t.a(), t.b()), t.standing());
        TreeMap<Long, TieView> out = new TreeMap<>();
        for (TownView a : towns) {
            for (TownView b : towns) {
                if (a.id().v() >= b.id().v() || geo.hops(a.land(), b.land()) > 1) continue;
                long k = pair(a.id(), b.id());
                int cur = old.getOrDefault(k, (int) (Dice.roll(seed, turn, STEP, k, 4) * 40) - 10);
                Optional<HouseId> ha = ix.realmHouse(a.land());
                Optional<HouseId> hb = ix.realmHouse(b.land());
                int target = 10;
                if (ha.isPresent() && ha.equals(hb)) target = 50;
                else if (ha.isPresent() && hb.isPresent()) {
                    if (rel.atWar(ha.get(), hb.get())) target = -60;
                    else if (ix.cultureOf(ha.get()).hostileTo(ix.cultureOf(hb.get()))) target = -45;
                    else if (rel.allied(ha.get(), hb.get())) target = 45;
                }
                int noise = (int) (Dice.roll(seed, turn, STEP, k, 5) * 7) - 3;
                int next = Math.max(-100, Math.min(100, cur + (target - cur) / 10 + noise));
                out.put(k, new TieView(a.id(), b.id(), next));
            }
        }
        return List.copyOf(out.values());
    }

    private static long pair(TownId a, TownId b) {
        return ((long) a.v() << 32) | b.v();
    }
}
