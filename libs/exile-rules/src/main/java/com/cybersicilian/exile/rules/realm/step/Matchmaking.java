package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.GrudgeSettled;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HouseJoined;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Married;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PactMade;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Step 7: unmarried adult heirs, highest rank first, seek a match: score = R + 15·claimGain + 10/(1 + rankGap), wed at
 * 40 or better on a coin flip, never within one house, close kin (parent, grandparent, sibling) or one given name.
 * A marriage between houses brings an alliance, a claim on the other's seat, and an end
 * to the grudges between them.
 * <p>Players (docs/plans/ck3-layer.md C5, #2313): a player house's seated characters seek too, and its seekers wed only
 * on its order: MARRY names the spouse, ACCEPT takes the best match NPC houses offer (on the same score and coin as an
 * NPC match). The spouse is an NPC house's member who holds no title and is no heir, and joins the player house (Ian,
 * 2026-12-05: a player never marries into an NPC house); the player house's claim is on the spouse's parent's title.
 */
final class Matchmaking {
    private Matchmaking() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        List<Person> free = ix.s.people().stream().filter(p -> single(ix, p)).toList();
        List<Person> seekers = free.stream().filter(p -> heir(ix, p) || ix.seated(p.id()))
                .sorted(Comparator.comparing((Person p) -> -rank(ix, p)).thenComparing(Person::id)).toList();
        Set<Integer> wed = new HashSet<>();
        for (Person a : seekers) {
            if (wed.contains(a.id().v())) continue;
            Culture ca = ix.cultureOf(a.house());
            Person best = null;
            int bestScore = Integer.MIN_VALUE;
            boolean player = x.player(a.house());
            Optional<PlayerOrder> order = x.order(a.house(), PlayerOrder.Kind.MARRY);
            boolean courted = x.order(a.house(), PlayerOrder.Kind.ACCEPT).filter(o -> o.target() == a.id().v())
                    .isPresent();
            if (player && order.isEmpty() && !courted) continue;
            for (Person b : free) {
                if (wed.contains(b.id().v()) || !suits(ix, ca, a, b)) continue;
                if (order.isPresent() && order.get().target() != b.id().v()) continue;
                int score = score(ix, a, b);
                if (score > bestScore) {
                    best = b;
                    bestScore = score;
                }
            }
            if (best == null) continue;
            boolean agreed = order.isPresent() || (bestScore >= x.t.marryScore()
                    && x.roll(a.id().v(), 1) * 1000 < x.t.marryPermille());
            if (!agreed) continue;
            wed.add(a.id().v());
            wed.add(best.id().v());
            marry(x, a, best);
        }
    }

    private static void marry(Ctx x, Person a, Person b) {
        Index ix = x.ix;
        LandId where = Vitals.home(ix, a.house());
        Married m = x.emit(new Married(x.head(25 + 5 * rank(ix, a), where, a.id().v(), b.id().v()), a.id(), b.id()));
        HouseId ha = a.house();
        HouseId hb = b.house();
        boolean joins = x.player(ha) && !x.player(hb);
        if (joins) {
            x.emit(new HouseJoined(x.head(10, where, List.of(m.cause()), b.id().v(), hb.v(), ha.v()), b.id(), hb, ha));
        }
        if (!x.rel().allied(ha, hb) && ix.realm(ha).isPresent() && ix.realm(hb).isPresent()) {
            x.emit(new PactMade(x.head(25, where, List.of(m.cause()), ha.v(), hb.v()),
                    new Pact(ha, hb, Pact.Kind.ALLIANCE, x.turn + x.t.allianceTurns(), true)));
        }
        primary(ix, a).ifPresent(h -> x.claim(hb, h.id(), Claim.Kind.MARRIAGE, 1, m.cause()));
        Optional<Holding> theirs = joins ? family(ix, b) : primary(ix, b);
        theirs.ifPresent(h -> x.claim(ha, h.id(), Claim.Kind.MARRIAGE, 1, m.cause()));
        for (Grudge g : ix.s.grudges()) {
            boolean between = (g.holder().equals(ha) && g.against().equals(hb))
                    || (g.holder().equals(hb) && g.against().equals(ha));
            if (between) {
                x.emit(new GrudgeSettled(x.head(35, where, List.of(m.cause(), g.cause()), ha.v(), hb.v()), g.id()));
            }
        }
    }

    /** The highest title of a parent (the father's first), for a spouse who left their house to wed. */
    private static Optional<Holding> family(Index ix, Person p) {
        for (Optional<PersonId> k : List.of(p.father(), p.mother())) {
            Optional<Holding> t = primary(ix, k.map(ix::person).orElse(null));
            if (t.isPresent()) return t;
        }
        return Optional.empty();
    }

    static boolean suits(Index ix, Culture ca, Person a, Person b) {
        return b.sex() != a.sex() && mayWed(ix, a, b) && ca.marries(ix.cultureOf(b.house()))
                && !ix.rel().atWar(a.house(), b.house()) && !ix.house(b.house()).player()
                && !(ix.house(a.house()).player() && heir(ix, b));
    }

    static int score(Index ix, Person a, Person b) {
        return ix.rel().tie(a.house(), b.house()) + (heir(ix, b) ? 15 : 0)
                + 10 / (1 + Math.abs(rank(ix, a) - rank(ix, b)));
    }

    /** Not close kin, not of one house, and not of one given name (no Kestra weds a Kestra). */
    static boolean mayWed(Index ix, Person a, Person b) {
        return !a.given().equals(b.given()) && !ix.closeKin(a, b);
    }

    static boolean single(Index ix, Person p) {
        if (!p.alive() || !ix.adult(p) || p.age(ix.turn()) > ix.c.tuning().marryMaxAge()) return false;
        if (!ix.house(p.house()).living() || !ix.cultureOf(p.house()).landed()) return false;
        return p.spouse().map(ix::person).map(s -> !s.alive()).orElse(true);
    }

    /** A holder, or the eldest living child of one. */
    static boolean heir(Index ix, Person p) {
        if (!ix.heldBy(p.id()).isEmpty()) return true;
        for (Optional<Person> parent : List.of(p.father().map(ix::person), p.mother().map(ix::person))) {
            if (parent.isEmpty() || ix.heldBy(parent.get().id()).isEmpty()) continue;
            Optional<Person> eldest = ix.children(parent.get().id()).stream().filter(Person::alive).findFirst();
            if (eldest.map(e -> e.id().equals(p.id())).orElse(false)) return true;
        }
        return false;
    }

    /** 1 + the rank of the highest title the person or a parent holds; 0 if none. */
    static int rank(Index ix, Person p) {
        int r = primary(ix, p).map(h -> h.rank().ordinal() + 1).orElse(0);
        for (Optional<Person> parent : List.of(p.father().map(ix::person), p.mother().map(ix::person))) {
            if (parent.isPresent()) r = Math.max(r, primary(ix, parent.get()).map(h -> h.rank().ordinal() + 1).orElse(0));
        }
        return r;
    }

    static Optional<Holding> primary(Index ix, Person p) {
        if (p == null) return Optional.empty();
        return ix.heldBy(p.id()).stream().min(Comparator.comparing(Holding::rank).reversed()
                .thenComparing(Holding::id));
    }
}
