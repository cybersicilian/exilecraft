package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Power;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Rank;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Step 6: unhappy vassals who share a grievance form a faction and demand a lower tithe; a refused faction, or a lone
 * vassal long discontent (at or below {@code lowOpinion}), may revolt, swearing to a friendlier rival or going free,
 * and a strong liege answers with war.
 * A small free barony may swear to a strong friendly neighbour of its own people.
 */
final class Unrest {
    private Unrest() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        Set<Integer> moved = new HashSet<>();
        Set<HouseId> busy = new HashSet<>();
        for (Holding l : ix.s.holdings()) {
            if (l.holder().isEmpty()) continue;
            List<Holding> vassals = ix.vassals(l).stream()
                    .filter(v -> v.holder().isPresent() && !v.holder().equals(l.holder())).toList();
            if (vassals.isEmpty()) continue;
            HouseId lh = ix.houseOf(l).orElseThrow();
            List<Holding> faction = faction(ix, vassals, lh).members();
            boolean refused = false;
            if (faction.size() >= 2) refused = demand(x, l, lh, faction);
            for (Holding v : vassals) {
                boolean inRefused = refused && faction.contains(v);
                if (!inRefused && v.lowSeasons() < 2) continue;
                long f = inRefused ? faction.stream().mapToLong(ix::power).sum() : ix.power(v);
                if (x.roll(v.id().v(), 1) >= Power.revoltChance(f, ix.power(l))) continue;
                revolt(x, v, l, lh, f, moved, busy);
            }
        }
        fealty(x, moved);
    }

    /** Unhappy vassals sharing a grievance, and the grievance (TAXED when none: an over-fair tithe counts as one). */
    record Faction(Grudge.Tag grievance, List<Holding> members) {
    }

    /** The biggest group of unhappy vassals sharing a grudge tag (an over-fair tithe counts as TAXED). */
    static Faction faction(Index ix, List<Holding> vassals, HouseId lh) {
        Map<Grudge.Tag, List<Holding>> by = new EnumMap<>(Grudge.Tag.class);
        for (Holding v : vassals) {
            if (v.opinion() > ix.c.tuning().factionOpinion()) continue;
            HouseId vh = ix.houseOf(v).orElseThrow();
            Set<Grudge.Tag> tags = new HashSet<>();
            for (Grudge g : ix.s.grudges()) if (g.holder().equals(vh) && g.against().equals(lh)) tags.add(g.tag());
            if (v.titheRatePermille() > ix.culture(v.culture()).fairTithe()) tags.add(Grudge.Tag.TAXED);
            for (Grudge.Tag t : tags) by.computeIfAbsent(t, k -> new ArrayList<>()).add(v);
        }
        List<Holding> best = List.of();
        Grudge.Tag why = Grudge.Tag.TAXED;
        long bestPower = -1;
        for (Map.Entry<Grudge.Tag, List<Holding>> group : by.entrySet()) {
            long p = group.getValue().stream().mapToLong(ix::power).sum();
            if (p > bestPower) {
                best = group.getValue();
                why = group.getKey();
                bestPower = p;
            }
        }
        return new Faction(why, best);
    }

    /**
     * Whether a liege grants a faction's demand when no player decides: always when the faction has 80% of the liege's
     * own strength, else unless the one deciding is proud (a faction forms only at half the liege's own, so a humbler
     * liege always grants). The council's steward reads it too ({@code realm.court.Council}), with its own leanings.
     */
    static boolean grants(long faction, long own, boolean proud) {
        return faction * 10 >= own * 8 || (!proud && faction * 100 >= own * 35);
    }

    /** Returns true when the demand was refused. */
    private static boolean demand(Ctx x, Holding l, HouseId lh, List<Holding> faction) {
        Index ix = x.ix;
        long f = faction.stream().mapToLong(ix::power).sum();
        long own = Math.max(1, ix.own(l));
        if (f * 2 < own) return false;
        List<HoldingId> ids = faction.stream().map(Holding::id).toList();
        LandId seat = ix.seat(l);
        FactionFormed formed = x.emit(new FactionFormed(x.head(Ctx.sal(25, l.rank()), seat, l.id().v()), l.id(), ids,
                Grudge.Tag.TAXED, (int) Math.min(Integer.MAX_VALUE, f)));
        boolean proud = ix.person(l.holder().get()).has(TraitTag.PROUD);
        boolean grant;
        if (x.player(lh)) grant = x.order(lh, PlayerOrder.Kind.GRANT).isPresent();
        else grant = grants(f, own, proud);
        if (grant) {
            x.emit(new DemandGranted(x.head(Ctx.sal(30, l.rank()), seat, List.of(formed.cause()), l.id().v()),
                    l.id(), ids));
            return false;
        }
        DemandRefused no = x.emit(new DemandRefused(x.head(Ctx.sal(30, l.rank()), seat, List.of(formed.cause()),
                l.id().v()), l.id(), ids));
        for (Holding v : faction) {
            x.grudge(ix.houseOf(v).orElseThrow(), lh, Grudge.Tag.TAXED, 40, v.holder(), no.cause(), ix.seat(v));
        }
        return true;
    }

    private static void revolt(Ctx x, Holding v, Holding l, HouseId lh, long rebels, Set<Integer> moved,
                               Set<HouseId> busy) {
        Index ix = x.ix;
        HouseId vh = ix.houseOf(v).orElseThrow();
        Optional<Holding> to = Optional.empty();
        int bestTie = 19;
        for (Holding t : ix.tops()) {
            Optional<HouseId> th = ix.houseOf(t);
            if (th.isEmpty() || th.get().equals(lh) || th.get().equals(vh) || t.rank().compareTo(v.rank()) <= 0) continue;
            if (ix.top(l).id().equals(t.id())) continue;
            boolean near = ix.lands(t).stream().anyMatch(a -> ix.lands(v).stream().anyMatch(b -> ix.geo.hops(a, b) <= 1));
            int tie = x.rel().tie(vh, th.get());
            if (near && tie > bestTie) {
                to = Optional.of(t);
                bestTie = tie;
            }
        }
        int rate = to.map(t -> Tithe.rateFor(ix, t, ix.culture(v.culture()))).orElse(0);
        moved.add(v.id().v());
        Revolted r = x.emit(new Revolted(x.head(Ctx.sal(55, v.rank()), ix.seat(v), vh.v(), v.id().v(), l.id().v()),
                v.id(), l.id(), to.map(Holding::id), rate));
        Holding top = ix.top(l);
        // After the fold the rebel's top is the new liege's realm (its holder is untouched this step), or itself.
        HouseId foe = to.flatMap(ix::houseOf).orElse(vh);
        if (busy.contains(lh) || busy.contains(foe) || x.player(lh) || x.rel().warOf(lh).isPresent()) return;
        if (x.rel().warOf(foe).isPresent()) return;
        if (ix.power(top) * 2 >= rebels * 3) {
            busy.add(lh);
            busy.add(foe);
            Wars.declare(x, lh, foe, v, War.Casus.REVOLT, r.cause());
        }
    }

    private static void fealty(Ctx x, Set<Integer> moved) {
        Index ix = x.ix;
        for (Holding b : ix.tops()) {
            if (b.rank() != Rank.BARONY || b.holder().isEmpty() || moved.contains(b.id().v())) continue;
            HouseId bh = ix.houseOf(b).orElseThrow();
            if (x.player(bh) || x.rel().warOf(bh).isPresent()) continue;
            for (Holding n : ix.tops()) {
                Optional<HouseId> nh = ix.houseOf(n);
                if (n.rank() == Rank.BARONY || nh.isEmpty() || nh.get().equals(bh)) continue;
                if (!n.culture().equals(b.culture()) || ix.power(b) * 10 >= ix.power(n) * 3) continue;
                boolean next = ix.lands(n).stream().anyMatch(a -> ix.geo.hops(a, b.lands().get(0)) == 1);
                if (!next || x.rel().tie(bh, nh.get()) <= 30) continue;
                if (x.roll(b.id().v(), 2) * 1000 >= x.t.fealtyPermille()) break;
                x.emit(new SworeFealty(x.head(Ctx.sal(35, b.rank()), ix.seat(b), List.of(), bh.v(), b.id().v(),
                        n.id().v()), b.id(), n.id(), 20, Tithe.rateFor(ix, n, ix.culture(b.culture()))));
                moved.add(b.id().v());
                break;
            }
        }
    }
}
