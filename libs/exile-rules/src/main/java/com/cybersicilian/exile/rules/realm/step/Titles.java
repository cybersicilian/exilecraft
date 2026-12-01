package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Dissolved;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Elevated;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Usurped;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.DeJure;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Rank;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Step 10: a ruler whose realms hold half a de jure duchy or kingdom creates or usurps it (the old holder keeps a LOST
 * claim); a vassal that has long outgrown its unloved liege rises to independence a rank up; a higher title with no
 * holder or no vassals dissolves. One title change per house per season.
 */
final class Titles {
    private Titles() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        Set<Integer> touched = new HashSet<>();
        for (Holding h : ix.s.holdings()) {
            boolean empty = h.rank() != Rank.BARONY && (h.holder().isEmpty() || ix.vassals(h).isEmpty());
            if (empty && !h.chartered()) {
                touched.add(h.id().v());
                x.emit(new Dissolved(x.head(Ctx.sal(50, h.rank()), ix.seat(h), h.id().v()), h.id()));
            }
        }
        Set<HouseId> acted = new HashSet<>();
        for (Holding t : ix.tops()) {
            Optional<HouseId> h = ix.houseOf(t);
            if (h.isEmpty() || !acted.add(h.get()) || touched.contains(t.id().v())) continue;
            claimTitle(x, h.get(), touched);
        }
        for (Holding v : ix.s.holdings()) {
            if (v.liege().isEmpty() || v.outgrowSeasons() < x.t.outgrowTurns() || touched.contains(v.id().v())) continue;
            if (touched.contains(v.liege().get().v())) continue;
            touched.add(v.id().v());
            elevate(x, v, touched);
        }
    }

    private static void claimTitle(Ctx x, HouseId house, Set<Integer> touched) {
        Index ix = x.ix;
        DeJure dj = ix.s.deJure();
        List<Holding> realms = ix.realms(house);
        Set<LandId> mine = new HashSet<>();
        realms.forEach(r -> mine.addAll(ix.lands(r)));
        Holding seatRealm = realms.get(0);
        for (HoldingId title : dj.titles()) {
            if (touched.contains(title.v())) continue;
            List<LandId> lands = dj.lands(title);
            long held = lands.stream().filter(mine::contains).count();
            if (held * 2 < lands.size()) continue;
            Holding existing = ix.holding(title);
            if (existing != null && ix.houseOf(existing).equals(Optional.of(house))) continue;
            Rank rank = dj.rankOf(title);
            List<HoldingId> rehomed = new ArrayList<>();
            for (Holding r : realms) {
                if (r.rank().compareTo(rank) >= 0 || touched.contains(r.id().v())) continue;
                if (ix.lands(r).stream().anyMatch(lands::contains)) rehomed.add(r.id());
            }
            if (existing == null && rehomed.isEmpty()) continue;
            if (existing != null && existing.chartered()) continue;
            Optional<Holding> over = realms.stream().filter(r -> r.rank().compareTo(rank) > 0).findFirst();
            Holding made = existing == null
                    ? new Holding(title, rank, List.of(), over.map(Holding::id), seatRealm.holder(),
                    seatRealm.culture(), 30, 0, 0, 80, false, 0)
                    : existing.withHolder(seatRealm.holder(), 60).withLiege(over.map(Holding::id), 30, 0);
            touched.add(title.v());
            rehomed.forEach(r -> touched.add(r.v()));
            Optional<HouseId> old = existing == null ? Optional.empty() : ix.houseOf(existing);
            Usurped u = x.emit(new Usurped(x.head(Ctx.sal(existing == null ? 55 : 60, rank), ix.seat(seatRealm),
                    house.v(), title.v()), made, existing == null ? Optional.empty() : existing.holder(), rehomed));
            old.ifPresent(o -> x.claim(o, title, Claim.Kind.LOST, 2, u.cause()));
            return;
        }
    }

    private static void elevate(Ctx x, Holding v, Set<Integer> touched) {
        Index ix = x.ix;
        DeJure dj = ix.s.deJure();
        Optional<HoldingId> up = switch (v.rank()) {
            case BARONY -> dj.duchyOf(v.lands().get(0));
            case DUCHY -> dj.kingdomOf(v.id());
            case KINGDOM -> Optional.empty();
        };
        Optional<Holding> created = up.filter(id -> ix.holding(id) == null && !touched.contains(id.v()))
                .map(id -> new Holding(id, v.rank().up(), List.of(), Optional.empty(), v.holder(), v.culture(), 30,
                        0, 0, 70, false, 0));
        created.ifPresent(c -> touched.add(c.id().v()));
        Rank shown = created.map(Holding::rank).orElse(v.rank());
        x.emit(new Elevated(x.head(Ctx.sal(60, shown), ix.seat(v), v.id().v()), v.id(), created));
    }
}
