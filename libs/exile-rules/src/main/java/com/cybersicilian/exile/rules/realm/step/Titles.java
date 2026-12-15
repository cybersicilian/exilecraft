package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Dissolved;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Elevated;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HoldingChangedHands;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Usurped;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Why;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.DeJure;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Rank;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Step 11: a ruler whose realms hold half a de jure duchy or kingdom creates or usurps it (the old holder keeps a LOST
 * claim); a vassal that has long outgrown its unloved liege rises to independence a rank up; a higher title with no
 * holder or no vassals dissolves. One title change per house per season. Each spring a duke or king who holds more
 * baronies himself than his rank keeps grants the farthest to a reeve's family (the demesne limit, #1562).
 */
final class Titles {
    /**
     * The demesne limit (Ian, 2026-12-14, #1562): the baronies a duke and a king keep in their own hand. Without it a
     * conqueror held every barony himself (17 to 45 of 40 lands' worth), no vassal was left to revolt and some
     * histories ended as one realm.
     */
    static final int DUKE_KEEPS = 3, KING_KEEPS = 5;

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
        if (Math.floorMod(x.turn, 4) == 0) demesne(x, touched);
    }

    /**
     * The demesne limit: a duke or king holding more baronies himself than his rank keeps grants one each spring, the
     * farthest from his seat (the higher id on a tie), to a reeve's family raised there, sworn to the liege the barony
     * had (to his own first title if it had none). Never the barony his seat stands in, never a player's (a player
     * grants their own), and nothing while a title of his changes this season.
     */
    private static void demesne(Ctx x, Set<Integer> touched) {
        Index ix = x.ix;
        Set<Integer> seen = new HashSet<>();
        for (Holding t : ix.s.holdings()) {
            if (t.rank() == Rank.BARONY || t.holder().isEmpty()) continue;
            PersonId p = t.holder().get();
            if (!seen.add(p.v())) continue;
            Person ruler = ix.person(p);
            if (ruler == null || !ruler.alive() || x.player(ruler.house())) continue;
            List<Holding> held = ix.heldBy(p);
            Holding first = held.stream().min(Comparator.comparing(Holding::rank).reversed()
                    .thenComparing(Holding::id)).orElseThrow();
            if (held.stream().anyMatch(h -> h.rank() != Rank.BARONY && touched.contains(h.id().v()))) continue;
            int keeps = first.rank() == Rank.KINGDOM ? KING_KEEPS : DUKE_KEEPS;
            List<Holding> own = held.stream().filter(b -> b.rank() == Rank.BARONY).toList();
            if (own.size() <= keeps) continue;
            LandId seat = ix.seat(first);
            Holding far = null;
            int farHops = -1;
            for (Holding b : own) {
                if (touched.contains(b.id().v()) || b.lands().contains(seat)) continue;
                int hops = ix.geo.hops(seat, ix.seat(b));
                if (hops > farHops || (hops == farHops && b.id().compareTo(far.id()) > 0)) {
                    far = b;
                    farHops = hops;
                }
            }
            if (far == null) continue;
            touched.add(far.id().v());
            LandId at = ix.seat(far);
            Person reeve = Succession.raise(x, far, at);
            Optional<HoldingId> liege = far.liege().or(() -> Optional.of(first.id()));
            x.emit(new HoldingChangedHands(x.head(Ctx.sal(30, far.rank()), at, reeve.id().v(), far.id().v()),
                    far.id(), Optional.of(reeve.id()), liege, Court.GRANT_OPINION,
                    Tithe.rateFor(ix, first, ix.culture(far.culture())), 100, Why.GRANTED));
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
