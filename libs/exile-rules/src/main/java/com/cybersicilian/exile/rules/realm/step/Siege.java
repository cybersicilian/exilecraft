package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Crossings;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Power;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.PendingSiege;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.SiegeOutcome;
import com.cybersicilian.exile.rules.realm.world.TownRank;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * One siege per war per season, against the goal's weakest town on land bordering the attacker, the seat last. Near
 * players it is raised and fought on-screen, with a deadline; otherwise it settles at p = A²/(A² + D²), where
 * A = 0.6·P_a·fed·e(h) (h: hops from the attacker's seat to the town, so power wanes far from home) and
 * D = (D_t + 0.4·(P_d + allies))·c, c the defence of the crossing the attacker comes in by (a pass 1.5, a ford, bridge
 * or sea lane 1.25, open ground 1). The siege is placed at that crossing's feature, so a war over a ford is fought at
 * the ford, on the battlefield every war there returns to; a pass or ford held gets its defenders' tower, a town
 * taken by another people gets their name for it. A sacking people burns another people's village or hamlet it sacks,
 * too small to be worth the holding, and it falls to a ruin (#1700); its own people's, a chartered town, a player's
 * town and one near players never burn. Taking the seat ends the war.
 */
public final class Siege {
    private Siege() {
    }

    static void season(Ctx x, War w, Holding realmA, Holding goal) {
        Index ix = x.ix;
        Optional<PendingSiege> pending = ix.s.pending().stream().filter(p -> p.war().equals(w.id())).findFirst();
        if (pending.isPresent()) {
            PendingSiege p = pending.get();
            Optional<TownView> town = ix.w.towns().stream().filter(t -> t.id().equals(p.town())).findFirst();
            Optional<SiegeOutcome> fought = ix.w.fought().stream()
                    .filter(f -> f.war().equals(w.id()) && f.town().equals(p.town())).findFirst();
            if (town.isEmpty()) settle(x, w, realmA, goal, null, false);
            else if (fought.isPresent()) settle(x, w, realmA, goal, town.get(), fought.get().attackerWon());
            else if (x.turn >= p.deadlineTurn()) settle(x, w, realmA, goal, town.get(), offScreen(x, w, realmA, goal, town.get()));
            return;
        }
        Optional<TownView> target = target(ix, realmA, goal);
        if (target.isEmpty()) {
            Peace.make(x, w, Side.ATTACKER, Optional.empty());
            return;
        }
        TownView t = target.get();
        if (t.nearPlayers()) {
            PendingSiege ps = new PendingSiege(w.id(), t.id(), x.turn, x.turn + x.t.siegeDeadline());
            x.emit(new SiegeRaised(fought(x, x.head(Ctx.sal(30, goal.rank()), t.land(), List.of(w.cause()),
                    w.attacker().v(), w.defender().v()), crossing(ix, realmA, t), goal), ps));
            return;
        }
        settle(x, w, realmA, goal, t, offScreen(x, w, realmA, goal, t));
    }

    private static Optional<TownView> target(Index ix, Holding realmA, Holding goal) {
        List<LandId> mine = ix.lands(realmA);
        Optional<TownView> seat = ix.seatTown(goal);
        Culture gc = ix.culture(goal.culture());
        return ix.townsUnder(goal).stream().min(Comparator
                .comparing((TownView t) -> seat.isPresent() && seat.get().id().equals(t.id()))
                .thenComparing(t -> mine.stream().noneMatch(m -> ix.geo.hops(m, t.land()) <= 1))
                .thenComparingLong(t -> Power.defence(t, gc))
                .thenComparing(TownView::id));
    }

    /** The off-screen roll. */
    private static boolean offScreen(Ctx x, War w, Holding realmA, Holding goal, TownView t) {
        return x.roll(w.id().v(), t.id().v()) < odds(x, w, realmA, goal, t);
    }

    static double odds(Ctx x, War w, Holding realmA, Holding goal, TownView t) {
        Index ix = x.ix;
        long pa = ix.power(realmA);
        for (HouseId a : w.alliesA()) pa += ix.realm(a).map(ix::power).orElse(0L);
        long pd = ix.realm(w.defender()).map(ix::power).orElse(0L);
        for (HouseId a : w.alliesD()) pd += ix.realm(a).map(ix::power).orElse(0L);
        int fed = ix.seatTown(realmA).map(TownView::fedPermille).orElse(1000);
        int reach = Power.reach(ix.geo.hops(ix.seat(realmA), t.land()));
        long attack = pa * 6 / 10 * fed / 1000 * reach / 1000;
        long defence = (Power.defence(t, ix.culture(goal.culture())) + pd * 4 / 10)
                * Crossings.defence(way(ix, realmA, t)) / 1000;
        return Power.siegeOdds(attack, defence);
    }

    /** The feature of the crossing the attacker comes in by, if it has one. */
    private static Optional<Integer> crossing(Index ix, Holding realmA, TownView t) {
        return way(ix, realmA, t).flatMap(Land.Link::feature);
    }

    /**
     * A siege's head, at its battlefield when the attacker comes in by a crossing's feature (the field there, or a new
     * one the siege makes, its cairn in the defenders' style), else at the town.
     */
    private static Head fought(Ctx x, Head h, Optional<Integer> f, Holding goal) {
        if (f.isEmpty()) return h;
        return x.place(new Site.Plan(Site.Kind.BATTLEFIELD, h.where(), Optional.empty(), f, goal.culture(),
                Optional.empty()), h);
    }

    /** A house that held a pass or ford against a siege raises a tower over it, once. */
    private static void fortify(Ctx x, War w, Holding goal, LandId land, Optional<Integer> f, SiegeSettled ev) {
        if (f.isEmpty()) return;
        Feature.Kind k = x.ix.geo.land(land).feature(f.get()).kind();
        if (k != Feature.Kind.PASS && k != Feature.Kind.FORD) return;
        Site.Plan tower = new Site.Plan(Site.Kind.WATCHTOWER, land, Optional.empty(), f, goal.culture(),
                Optional.of(w.defender()));
        if (x.find(tower).isEmpty()) x.site(new SiteId(x.newId()), tower, ev.cause(), 20, w.defender().v());
    }

    /** The crossing the attacker comes in by. */
    private static Optional<Land.Link> way(Index ix, Holding realmA, TownView t) {
        return Crossings.into(ix.geo, t.land(), ix.lands(realmA));
    }

    private static void settle(Ctx x, War w, Holding realmA, Holding goal, TownView t, boolean won) {
        Index ix = x.ix;
        if (t == null) {
            Peace.make(x, w, Side.NONE, Optional.empty());
            return;
        }
        Culture ac = ix.cultureOf(w.attacker());
        boolean seat = ix.seatTown(goal).map(s -> s.id().equals(t.id())).orElse(false);
        Outcome out = Outcome.HELD;
        long loot = 0;
        int dead = 0;
        Optional<TownId> lootTo = Optional.empty();
        int score = w.score() - 25;
        if (won) {
            score = seat ? 100 : w.score() + 25;
            out = ac.sacks() ? Outcome.SACKED : Outcome.TAKEN;
            if (ac.sacks()) {
                Optional<TownView> home = ix.seatTown(realmA).filter(h -> !h.id().equals(t.id()));
                if (home.isPresent()) {
                    loot = x.purse(t) / 2;
                    lootTo = Optional.of(home.get().id());
                }
                dead = t.population() * 15 / 100;
                boolean spared = t.player() || t.nearPlayers()
                        || ix.barony(t.land()).map(Holding::chartered).orElse(false);
                boolean strangers = ix.barony(t.land()).map(b -> !b.culture().equals(ac.id())).orElse(true);
                if (t.rank().compareTo(TownRank.VILLAGE) <= 0 && strangers && !spared) out = Outcome.RAZED;
            }
        }
        Optional<Person> victor = won ? ix.ruler(w.attacker()) : Optional.empty();
        Optional<Integer> f = crossing(ix, realmA, t);
        SiegeSettled ev = x.emit(new SiegeSettled(fought(x, x.head(Ctx.sal(35, goal.rank()) + (seat ? 10 : 0),
                t.land(), List.of(w.cause()), w.attacker().v(), w.defender().v(), t.id().v()), f, goal), w.id(), t.id(),
                out, loot, lootTo, dead, Math.max(-100, Math.min(100, score)), victor.map(Person::id)));
        if (out == Outcome.HELD) fortify(x, w, goal, t.land(), f, ev);
        if (out == Outcome.TAKEN) {
            x.dwelling(t.land()).filter(s -> s.settlement() && s.standing() && !s.namer().equals(ac.id())).ifPresent(s ->
                    x.emit(new SiteRenamed(x.head(15, t.land(), List.of(ev.cause()), w.attacker().v()).at(s), s.id(),
                            new Site.Name(ac.id(), x.turn))));
        }
        if (out == Outcome.RAZED) {
            x.dwelling(t.land()).filter(s -> s.settlement() && s.standing()).ifPresent(s ->
                    x.emit(new SiteFell(x.head(0, t.land(), List.of(ev.cause()), t.id().v()), s.id(), Site.How.RAZED)));
        }
        if (out == Outcome.SACKED || out == Outcome.RAZED) {
            x.grudge(w.defender(), w.attacker(), Grudge.Tag.SACKED, 50, ix.ruler(w.defender()).map(Person::id),
                    ev.cause(), t.land());
        }
        if (won && x.roll(w.id().v(), 77) < 0.3) slay(x, w, ev, t.land());
    }

    /** A named defender, one who holds no title (titles change hands only by succession), falls. */
    private static void slay(Ctx x, War w, SiegeSettled ev, LandId where) {
        Index ix = x.ix;
        Optional<Person> fallen = ix.members(w.defender()).stream()
                .filter(p -> ix.adult(p) && ix.heldBy(p.id()).isEmpty()).findFirst();
        if (fallen.isEmpty()) return;
        PersonDied d = x.emit(new PersonDied(x.head(30, where, List.of(ev.cause()), fallen.get().id().v())
                .like(ev.head()), fallen.get().id(), Death.WAR));
        x.grudge(w.defender(), w.attacker(), Grudge.Tag.KIN_SLAIN, 80, ix.ruler(w.defender()).map(Person::id),
                d.cause(), where);
    }
}
