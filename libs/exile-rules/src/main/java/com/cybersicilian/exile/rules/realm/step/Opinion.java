package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Drifted;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HoldingDrift;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Step 3: each vassal's opinion of its liege moves 15% of the way to a target built from the tithe, kinship, distance,
 * the liege's wars, famine help, legitimacy and grudges. Drift is state, not news: it rides in one quiet event.
 */
final class Opinion {
    private Opinion() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        List<HoldingDrift> drift = new ArrayList<>();
        for (Holding v : ix.s.holdings()) {
            if (v.liege().isEmpty() || v.holder().isEmpty()) continue;
            Holding l = ix.holding(v.liege().get());
            if (l.holder().isEmpty() || l.holder().equals(v.holder())) continue;
            int target = target(ix, v, l);
            int o = Math.max(-100, Math.min(100, v.opinion() + (target - v.opinion()) * x.t.opinionPct() / 100));
            int low = o <= x.t.lowOpinion() ? v.lowSeasons() + 1 : 0;
            boolean outgrown = ix.own(v) * 2 > ix.own(l) * 3 && o < 0;
            int grow = outgrown ? v.outgrowSeasons() + 1 : 0;
            if (o != v.opinion() || low != v.lowSeasons() || grow != v.outgrowSeasons()) {
                drift.add(new HoldingDrift(v.id(), o, low, grow));
            }
        }
        if (!drift.isEmpty()) x.emit(new Drifted(x.head(0, LandId.NONE), drift, List.of(), List.of()));
    }

    /** T, the opinion this vassal drifts toward (the spec's formula, term by term). */
    static int target(Index ix, Holding v, Holding l) {
        Person vp = ix.person(v.holder().get());
        Person lp = ix.person(l.holder().get());
        Culture vc = ix.culture(v.culture());
        HouseId vh = vp.house();
        HouseId lh = lp.house();
        int turn = ix.turn();
        int fair = Math.max(1, vc.fairTithe());
        int t = vc.baseline();
        t += 12 * affinity(vp, lp);
        t -= 60 * Math.max(0, v.titheRatePermille() - fair) / fair;
        boolean rival = ix.s.claims().stream().anyMatch(c -> c.house().equals(vh) && c.on().equals(l.id()));
        t -= rival ? 25 : 0;
        t += kin(ix, vp, lp) ? 20 : 0;
        t -= 4 * Math.max(0, ix.geo.hops(ix.seat(l), ix.seat(v)) - 2);
        long direct = ix.vassals(l).stream().filter(h -> !h.holder().equals(l.holder())).count();
        t -= 5 * (int) Math.max(0, direct - 3 - (lp.has(TraitTag.JUST) ? 1 : 0));
        boolean lost = false;
        boolean won = false;
        for (Claim c : ix.s.claims()) {
            if (c.kind() != Claim.Kind.LOST || c.sinceTurn() < turn - 4) continue;
            if (c.house().equals(lh)) lost = true;
            Holding on = ix.holding(c.on());
            if (on != null && ix.houseOf(on).equals(Optional.of(lh))) won = true;
        }
        t += won ? 15 : 0;
        t -= lost ? 20 : 0;
        Optional<TownView> seat = ix.seatTown(v);
        if (seat.isPresent() && seat.get().fedPermille() < 600) {
            boolean aided = ix.seatTown(l).map(s -> s.stockDays() >= 8).orElse(false);
            t += aided ? 25 : -30;
        }
        t -= (100 - l.legitimacy()) * 3 / 10;
        t -= ix.rel().heat(vh, lh) / 10;
        return Math.max(-100, Math.min(100, t));
    }

    /** Shared leanings minus clashing ones, -2..2. */
    static int affinity(Person a, Person b) {
        int score = 0;
        for (TraitTag tag : a.traits()) {
            if (b.has(tag)) score++;
            else if (tag.opposite() != tag && b.has(tag.opposite())) score--;
        }
        return Math.max(-2, Math.min(2, score));
    }

    /** Close kin (parent, child, sibling, spouse) or married into each other's house; a distant cousin is not. */
    static boolean kin(Index ix, Person a, Person b) {
        if (a.spouse().equals(Optional.of(b.id()))) return true;
        if (a.father().equals(Optional.of(b.id())) || a.mother().equals(Optional.of(b.id()))) return true;
        if (b.father().equals(Optional.of(a.id())) || b.mother().equals(Optional.of(a.id()))) return true;
        if (a.father().isPresent() && a.father().equals(b.father())) return true;
        Person sa = a.spouse().map(ix::person).orElse(null);
        Person sb = b.spouse().map(ix::person).orElse(null);
        return (sa != null && sa.house().equals(b.house())) || (sb != null && sb.house().equals(a.house()));
    }
}
