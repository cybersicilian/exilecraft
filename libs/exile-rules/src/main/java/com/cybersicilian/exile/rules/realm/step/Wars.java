package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Crossings;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Power;
import com.cybersicilian.exile.rules.realm.calc.Relations;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PactBroken;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.WarDeclared;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.WarId;
import com.cybersicilian.exile.rules.realm.model.Pact;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Step 9: wars under way besiege one town each (see {@link Siege}) or make peace (see {@link Peace}); then rulers with
 * a claim, a hated neighbour or a conquering people weigh a declaration:
 * s = aggression·(1 + AMBITIOUS)·P_a/(P_a + P_d + allies_d) − 0.5 + 0.15·claim − 0.1·PIOUS, declared above 0.2.
 * A tributary's protector counts among the defender's allies and answers for it (#1917); a declaration shuts the
 * roads: trade pacts between either side's houses and the other's leader are broken off (#1916).
 */
public final class Wars {
    private Wars() {
    }

    private record Goal(Holding goal, HouseId defender, War.Casus casus, int strength, Cause cause) {
    }

    static void run(Ctx x) {
        Set<HouseId> busy = new HashSet<>();
        for (War w : x.ix.s.wars()) {
            busy.add(w.attacker());
            busy.add(w.defender());
            busy.addAll(w.alliesA());
            busy.addAll(w.alliesD());
            Peace.progress(x, w);
        }
        Set<HouseId> seen = new HashSet<>();
        for (Holding t : x.ix.tops()) {
            Optional<HouseId> h = x.ix.houseOf(t);
            if (h.isEmpty() || !seen.add(h.get()) || busy.contains(h.get())) continue;
            consider(x, h.get(), t, busy);
        }
    }

    private static void consider(Ctx x, HouseId h, Holding realm, Set<HouseId> busy) {
        Index ix = x.ix;
        Culture cu = ix.cultureOf(h);
        if (!cu.landed() || cu.aggression() <= 0 || x.order(h, PlayerOrder.Kind.HOLD_PEACE).isPresent()) return;
        List<Goal> goals = new ArrayList<>();
        if (x.player(h)) {
            x.order(h, PlayerOrder.Kind.DECLARE).map(o -> ix.holding(new HoldingId(o.target())))
                    .flatMap(g -> pressed(x, h, realm, g))
                    .ifPresent(g -> declare(x, h, g.defender(), g.goal(), g.casus(), g.cause()));
            return;
        }
        for (Claim c : ix.s.claims()) {
            Holding g = c.house().equals(h) ? ix.holding(c.on()) : null;
            if (g == null) continue;
            ix.houseOf(ix.top(g)).filter(d -> !d.equals(h))
                    .ifPresent(d -> goals.add(new Goal(g, d, War.Casus.CLAIM, c.strength(), c.cause())));
        }
        for (Holding other : ix.tops()) {
            Optional<HouseId> d = ix.houseOf(other);
            if (d.isEmpty() || d.get().equals(h)) continue;
            Optional<Holding> border = weakestBorder(ix, realm, other);
            if (border.isEmpty()) continue;
            if (cu.conquest()) goals.add(new Goal(border.get(), d.get(), War.Casus.CONQUEST, 0, null));
            else if (x.rel().tie(h, d.get()) <= -40) {
                goals.add(new Goal(border.get(), d.get(), War.Casus.HOSTILITY, 0, null));
            }
        }
        Person ruler = ix.person(realm.holder().get());
        long pa0 = ix.power(realm);
        long purse = ix.seatTown(realm).map(TownView::treasuryCopper).orElse(0L);
        if (purse * 1_000_000 < ix.levy(realm) * 400) return;
        Goal best = null;
        double bestScore = x.t.declarePermille() / 1000.0;
        for (Goal g : goals) {
            if (busy.contains(g.defender()) || !open(x.rel(), h, g.defender())) continue;
            if (reach(ix, realm, g.goal()) > x.t.reachHops()) continue;
            long pa = pa0 * Power.reach(ix.geo.hops(ix.seat(realm), ix.seat(g.goal()))) / 1000;
            long pd = ix.realm(g.defender()).map(ix::power).orElse(0L);
            long allies = defendersOf(x, g.defender(), h, List.of()).stream()
                    .mapToLong(a -> ix.realm(a).map(ix::power).orElse(0L)).sum();
            double s = cu.aggression() / 1000.0 * (ruler.has(TraitTag.AMBITIOUS) ? 2 : 1) * pa
                    / Math.max(1.0, pa + pd + allies) - 0.5 + 0.15 * g.strength()
                    - (ruler.has(TraitTag.PIOUS) ? 0.1 : 0);
            if (s > bestScore) {
                best = g;
                bestScore = s;
            }
        }
        if (best == null) return;
        busy.add(h);
        busy.add(best.defender());
        declare(x, h, best.defender(), best.goal(), best.casus(), best.cause());
    }

    /**
     * What a player house's declaration presses (docs/plans/ck3-layer.md): what any house's would, a claim on the goal
     * (its strongest), else, in reach, a conquering people's or a hated neighbour's land. Without one there is no war.
     */
    private static Optional<Goal> pressed(Ctx x, HouseId h, Holding realm, Holding g) {
        Index ix = x.ix;
        if (g == null) return Optional.empty();
        Optional<HouseId> d = ix.houseOf(ix.top(g)).filter(o -> !o.equals(h));
        if (d.isEmpty()) return Optional.empty();
        Claim best = null;
        for (Claim c : ix.s.claims()) {
            if (c.house().equals(h) && c.on().equals(g.id()) && (best == null || c.strength() > best.strength())) best = c;
        }
        if (best != null) return Optional.of(new Goal(g, d.get(), War.Casus.CLAIM, best.strength(), best.cause()));
        if (reach(ix, realm, g) > x.t.reachHops()) return Optional.empty();
        if (ix.cultureOf(h).conquest()) return Optional.of(new Goal(g, d.get(), War.Casus.CONQUEST, 0, null));
        if (x.rel().tie(h, d.get()) <= -40) return Optional.of(new Goal(g, d.get(), War.Casus.HOSTILITY, 0, null));
        return Optional.empty();
    }

    /** Neither the same house, nor allied, nor under truce, nor tributary and protector. */
    static boolean open(Relations rel, HouseId a, HouseId b) {
        return !a.equals(b) && !rel.allied(a, b) && rel.pact(a, b, Pact.Kind.TRUCE).isEmpty()
                && rel.pact(a, b, Pact.Kind.TRIBUTE).isEmpty();
    }

    private static int reach(Index ix, Holding realm, Holding goal) {
        int best = 99;
        for (LandId a : ix.lands(realm)) for (LandId b : ix.lands(goal)) best = Math.min(best, ix.geo.hops(a, b));
        return best;
    }

    /** The neighbour's border barony that is weakest as the attacker would meet it, across its crossing. */
    private static Optional<Holding> weakestBorder(Index ix, Holding realm, Holding other) {
        List<LandId> mine = ix.lands(realm);
        Holding best = null;
        long bestPower = Long.MAX_VALUE;
        for (LandId l : ix.lands(other)) {
            if (mine.stream().noneMatch(m -> ix.geo.adjacent(m, l))) continue;
            Holding b = ix.barony(l).orElseThrow();
            long p = ix.power(b) * Crossings.defence(Crossings.into(ix.geo, l, mine)) / 1000;
            if (best == null || p < bestPower) {
                best = b;
                bestPower = p;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Houses allied to {@code h} and free to join a war against {@code enemy}. */
    static List<HouseId> alliesOf(Ctx x, HouseId h, HouseId enemy) {
        List<HouseId> out = new ArrayList<>();
        for (Pact p : x.ix.s.pacts()) {
            if (p.kind() != Pact.Kind.ALLIANCE || !(p.a().equals(h) || p.b().equals(h))) continue;
            HouseId o = p.a().equals(h) ? p.b() : p.a();
            if (o.equals(enemy) || x.rel().allied(o, enemy) || x.rel().warOf(o).isPresent()) continue;
            if (x.ix.realm(o).isPresent() && !out.contains(o)) out.add(o);
        }
        return out;
    }

    /**
     * Who answers for a defender: its allies free to join, less any bound to the attacker's side, and the protector
     * it pays tribute to (#1917), who comes unless it is the enemy, bound to the attacker's side or at war already.
     */
    static List<HouseId> defendersOf(Ctx x, HouseId d, HouseId a, List<HouseId> alliesA) {
        Relations rel = x.rel();
        List<HouseId> out = new ArrayList<>(alliesOf(x, d, a));
        rel.protector(d).filter(p -> !p.equals(a) && !out.contains(p) && !rel.allied(p, a)
                && rel.warOf(p).isEmpty() && x.ix.realm(p).isPresent()).ifPresent(out::add);
        out.removeIf(o -> alliesA.contains(o) || alliesA.stream().anyMatch(y -> rel.allied(o, y)));
        return out;
    }

    /**
     * Declares a war if the two houses are open to one; {@code cause} null means the declaration is its own cause. The
     * attacker's allies answer first; a defender's ally bound to any of them stays home, so no two houses on opposite
     * sides are ever allied.
     */
    static void declare(Ctx x, HouseId a, HouseId d, Holding goal, War.Casus casus, Cause cause) {
        Index ix = x.ix;
        if (!open(x.rel(), a, d) || ix.realm(a).isEmpty()) return;
        List<HouseId> alliesA = alliesOf(x, a, d);
        List<HouseId> alliesD = defendersOf(x, d, a, alliesA);
        long levyA = ix.realm(a).map(ix::levy).orElse(0L);
        long levyD = ix.realm(d).map(ix::levy).orElse(0L);
        for (HouseId h : alliesA) levyA += ix.realm(h).map(ix::levy).orElse(0L);
        for (HouseId h : alliesD) levyD += ix.realm(h).map(ix::levy).orElse(0L);
        WarId id = new WarId(x.newId());
        List<Cause> causes = cause == null || cause.eventId() < 0 ? List.of() : List.of(cause);
        Head head = x.head(Ctx.sal(50, goal.rank()), ix.seat(goal), causes, a.v(), d.v(), goal.id().v());
        Cause why = cause == null ? new Cause(head.id(), x.turn) : cause;
        War war = new War(id, a, d, alliesA, alliesD, casus, goal.id(), 0, x.turn, (int) Math.min(Integer.MAX_VALUE,
                levyA), (int) Math.min(Integer.MAX_VALUE, levyD), why);
        WarDeclared declared = x.emit(new WarDeclared(head, war));
        shut(x, declared, a, alliesA, d, true);
        shut(x, declared, d, alliesD, a, false);
    }

    /**
     * The embargo a war brings (#1916): the trade pacts {@code leader} and every house allied to it hold with the
     * other side's leader are broken off, by the one that shuts its roads. Allies who stay out of the fight shut
     * theirs too; no grudge is sworn for it. A realm that fights on the far side is at war with them, which shuts
     * the road by itself. The two leaders' own pact is one pact: {@code own} says whether this side is the one to
     * break it (the attacker's).
     */
    private static void shut(Ctx x, WarDeclared declared, HouseId leader, List<HouseId> joined, HouseId enemy,
                             boolean own) {
        Relations rel = x.rel();
        List<HouseId> side = new ArrayList<>();
        side.add(leader);
        for (HouseId h : joined) if (!side.contains(h)) side.add(h);
        for (Pact p : x.ix.s.pacts()) {
            if (p.kind() != Pact.Kind.ALLIANCE || !(p.a().equals(leader) || p.b().equals(leader))) continue;
            HouseId o = p.a().equals(leader) ? p.b() : p.a();
            if (!o.equals(enemy) && !side.contains(o)) side.add(o);
        }
        for (HouseId h : side) {
            if ((h.equals(leader) && !own) || rel.pact(h, enemy, Pact.Kind.TRADE).isEmpty()) continue;
            x.emit(new PactBroken(x.head(10, Vitals.home(x.ix, h), List.of(declared.cause()), h.v(), enemy.v()), h,
                    enemy, Pact.Kind.TRADE));
        }
    }
}
