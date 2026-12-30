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
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;

/**
 * Step 3: each vassal's opinion of its liege moves 15% of the way to a target built from the tithe, kinship, distance,
 * the liege's wars, famine help, legitimacy and grudges ({@link Regard}, one term each, which a court shows). Drift is
 * state, not news: it rides in one quiet event.
 */
final class Opinion {
    private Opinion() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        List<HoldingDrift> drift = new ArrayList<>();
        for (Holding v : ix.s.holdings()) {
            Holding l = heeds(ix, v);
            if (l == null) continue;
            int o = drifted(ix, v, l);
            int low = o <= x.t.lowOpinion() ? v.lowSeasons() + 1 : 0;
            boolean outgrown = ix.own(v) * 2 > ix.own(l) * 3 && o < 0;
            int grow = outgrown ? v.outgrowSeasons() + 1 : 0;
            if (o != v.opinion() || low != v.lowSeasons() || grow != v.outgrowSeasons()) {
                drift.add(new HoldingDrift(v.id(), o, low, grow));
            }
        }
        if (!drift.isEmpty()) x.emit(new Drifted(x.head(0, LandId.NONE), drift, List.of(), List.of()));
    }

    /** The liege whose opinion this vassal drifts on this season, or null: none, no holder, or its own holder. */
    static Holding heeds(Index ix, Holding v) {
        if (v.liege().isEmpty() || v.holder().isEmpty()) return null;
        Holding l = ix.holding(v.liege().get());
        return l.holder().isEmpty() || l.holder().equals(v.holder()) ? null : l;
    }

    /** The vassal's opinion of {@code l} after this season's drift: 15% of the way to {@link #target}. */
    static int drifted(Index ix, Holding v, Holding l) {
        int target = target(ix, v, l);
        return Math.max(-100, Math.min(100, v.opinion() + (target - v.opinion()) * ix.c.tuning().opinionPct() / 100));
    }

    /** T, the opinion this vassal drifts toward: the sum of its {@link #terms}, held to -100..100. */
    static int target(Index ix, Holding v, Holding l) {
        int t = 0;
        for (int term : terms(ix, v, l).values()) t += term;
        return Math.max(-100, Math.min(100, t));
    }

    /** The spec's formula, term by term (zero terms included), in {@link Regard} order. */
    static EnumMap<Regard, Integer> terms(Index ix, Holding v, Holding l) {
        Person vp = ix.person(v.holder().get());
        Person lp = ix.person(l.holder().get());
        Culture vc = ix.culture(v.culture());
        HouseId vh = vp.house();
        HouseId lh = lp.house();
        int turn = ix.turn();
        int fair = Math.max(1, vc.fairTithe());
        EnumMap<Regard, Integer> t = new EnumMap<>(Regard.class);
        t.put(Regard.BASELINE, vc.baseline());
        t.put(Regard.LEANINGS, 12 * affinity(vp, lp));
        t.put(Regard.TITHE, -(60 * Math.max(0, v.titheRatePermille() - fair) / fair));
        boolean rival = ix.s.claims().stream().anyMatch(c -> c.house().equals(vh) && c.on().equals(l.id()));
        t.put(Regard.RIVAL_CLAIM, rival ? -25 : 0);
        t.put(Regard.KIN, kin(ix, vp, lp) ? 20 : 0);
        t.put(Regard.DISTANCE, -(4 * Math.max(0, ix.geo.hops(ix.seat(l), ix.seat(v)) - 2)));
        long direct = ix.vassals(l).stream().filter(h -> !h.holder().equals(l.holder())).count();
        t.put(Regard.CROWDED_COURT, -(5 * (int) Math.max(0, direct - 3 - (lp.has(TraitTag.JUST) ? 1 : 0))));
        boolean lost = false;
        boolean won = false;
        for (Claim c : ix.s.claims()) {
            if (c.kind() != Claim.Kind.LOST || c.sinceTurn() < turn - 4) continue;
            if (c.house().equals(lh)) lost = true;
            Holding on = ix.holding(c.on());
            if (on != null && ix.houseOf(on).equals(Optional.of(lh))) won = true;
        }
        t.put(Regard.WAR_WON, won ? 15 : 0);
        t.put(Regard.WAR_LOST, lost ? -20 : 0);
        Optional<TownView> seat = ix.seatTown(v);
        int famine = 0;
        if (seat.isPresent() && seat.get().fedPermille() < 600) {
            boolean aided = ix.seatTown(l).map(s -> s.stockDays() >= 8).orElse(false);
            famine = aided ? 25 : -30;
        }
        t.put(Regard.FAMINE, famine);
        t.put(Regard.LEGITIMACY, -((100 - l.legitimacy()) * 3 / 10));
        t.put(Regard.GRUDGE, -(ix.rel().heat(vh, lh) / 10));
        return t;
    }

    /** Shared leanings minus clashing ones, -2..2. */
    static int affinity(Person a, Person b) {
        return TraitTag.affinity(a.traits(), b.traits());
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
