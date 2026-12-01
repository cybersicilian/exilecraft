package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A war's season: settle at |score| ≥ 100; white peace with an 8-turn truce when, after its first season, both sides'
 * levies fall below 40% of their start (55% with Starwatch witnessing), or the war outlasts its people's patience, or
 * it is moot (its goal gone, the attacker landless, the goal's realm no longer the defender's); otherwise one siege.
 * Terms, in order: cede the goal, tribute, surrender an artifact.
 */
final class Peace {
    private Peace() {
    }

    static void progress(Ctx x, War w) {
        Index ix = x.ix;
        Holding goal = ix.holding(w.goal());
        Optional<Holding> ra = ix.realm(w.attacker());
        boolean moot = goal == null || ra.isEmpty() || !ix.houseOf(ix.top(goal)).equals(Optional.of(w.defender()));
        if (moot) {
            make(x, w, Side.NONE, Optional.empty());
            return;
        }
        if (w.score() >= 100) {
            make(x, w, Side.ATTACKER, witness(x, w));
            return;
        }
        if (w.score() <= -100) {
            make(x, w, Side.DEFENDER, witness(x, w));
            return;
        }
        Optional<HouseId> witness = witness(x, w);
        int thr = witness.isPresent() ? x.t.witnessPermille() : x.t.exhaustPermille();
        long la = ra.map(ix::levy).orElse(0L);
        long ld = ix.realm(w.defender()).map(ix::levy).orElse(0L);
        // A war is spent only after a season of fighting: levies lost to the same season's revolts are not exhaustion.
        boolean spent = x.turn > w.startTurn() && la * 1000 < (long) w.levyStartA() * thr
                && ld * 1000 < (long) w.levyStartD() * thr;
        boolean old = x.turn - w.startTurn() > ix.cultureOf(w.attacker()).maxWarTurns();
        if (spent || old) {
            make(x, w, Side.NONE, witness);
            return;
        }
        Siege.season(x, w, ra.get(), goal);
    }

    /** A landless house (Starwatch) standing well (tie ≥ 40) with both sides. */
    private static Optional<HouseId> witness(Ctx x, War w) {
        for (House h : x.ix.s.houses()) {
            Culture cu = x.ix.culture(h.culture());
            if (cu.landed() || !h.living() || x.ix.members(h.id()).isEmpty()) continue;
            if (x.rel().tie(h.id(), w.attacker()) >= 40 && x.rel().tie(h.id(), w.defender()) >= 40) {
                return Optional.of(h.id());
            }
        }
        return Optional.empty();
    }

    static void make(Ctx x, War w, Side winner, Optional<HouseId> witness) {
        Index ix = x.ix;
        Holding goal = ix.holding(w.goal());
        LandId where = goal == null ? LandId.NONE : ix.seat(goal);
        HouseId loser = winner == Side.ATTACKER ? w.defender() : w.attacker();
        HouseId victor = winner == Side.ATTACKER ? w.attacker() : w.defender();
        List<Term> terms = new ArrayList<>();
        long tribute = 0;
        Optional<TownId> from = Optional.empty();
        Optional<TownId> to = Optional.empty();
        Optional<Artifact> prize = Optional.empty();
        if (winner == Side.NONE) {
            terms.add(Term.WHITE);
        } else {
            if (winner == Side.ATTACKER) terms.add(Term.CEDE);
            Optional<TownView> pay = ix.realm(loser).flatMap(ix::seatTown);
            Optional<TownView> get = ix.realm(victor).flatMap(ix::seatTown);
            if (winner == Side.DEFENDER && pay.isPresent() && get.isPresent() && !pay.equals(get)) {
                tribute = x.purse(pay.get()) / 4;
                if (tribute > 0) {
                    terms.add(Term.TRIBUTE);
                    from = Optional.of(pay.get().id());
                    to = Optional.of(get.get().id());
                }
            }
            prize = ix.s.artifacts().stream().filter(a -> a.holder().equals(Optional.of(loser))).findFirst();
            if (prize.isPresent()) terms.add(Term.ARTIFACT);
        }
        int sal = goal == null ? 45 : Ctx.sal(45, goal.rank());
        PeaceMade pm = x.emit(new PeaceMade(x.head(sal, where, List.of(w.cause()), w.attacker().v(), w.defender().v()),
                w.id(), w.casus(), winner, terms, tribute, from, to, x.turn + x.t.truceTurns()));
        if (winner == Side.NONE) witness.ifPresent(h -> x.emit(new Witnessed(x.head(30, where, List.of(pm.cause()), h.v()), w.id(), h)));
        if (winner == Side.NONE) return;
        prize.ifPresent(a -> x.emit(new ArtifactMoved(x.head(40, where, List.of(pm.cause()), a.id().v(), victor.v()),
                a.id(), Optional.of(victor), Optional.empty(), Loss.SURRENDERED)));
        for (Grudge g : ix.s.grudges()) {
            if (g.holder().equals(victor) && g.against().equals(loser)) {
                x.emit(new GrudgeSettled(x.head(35, where, List.of(pm.cause(), g.cause()), victor.v(), loser.v()),
                        g.id()));
            }
        }
        x.grudge(loser, victor, Grudge.Tag.BLED_IN_WAR, 40, ix.ruler(loser).map(Person::id), pm.cause(), where);
        if (winner == Side.ATTACKER && goal != null) cede(x, w, goal, pm);
    }

    private static void cede(Ctx x, War w, Holding goal, PeaceMade pm) {
        Index ix = x.ix;
        Holding top = ix.realm(w.attacker()).orElseThrow();
        if (ix.top(goal).id().equals(top.id())) return;
        Optional<HouseId> old = ix.houseOf(goal);
        boolean under = goal.rank().compareTo(top.rank()) < 0;
        int rate = under ? Tithe.rateFor(ix, top, ix.culture(goal.culture())) : 0;
        boolean keepHolder = w.casus() == War.Casus.REVOLT && under;
        Optional<PersonId> cadet = under ? Heirs.cadet(ix, w.attacker(), top).map(Person::id) : Optional.empty();
        Optional<PersonId> holder = keepHolder ? goal.holder() : cadet.or(top::holder);
        x.emit(new HoldingChangedHands(x.head(Ctx.sal(40, goal.rank()), ix.seat(goal), List.of(pm.cause()),
                goal.id().v(), w.attacker().v()), goal.id(), holder, under ? Optional.of(top.id()) : Optional.empty(),
                keepHolder ? -10 : cadet.isPresent() ? 30 : 0, rate, keepHolder ? goal.legitimacy() : 60, Why.CEDED));
        if (!keepHolder && old.isPresent() && !old.get().equals(w.attacker())) {
            x.claim(old.get(), goal.id(), Claim.Kind.LOST, 2, pm.cause());
        }
    }
}
