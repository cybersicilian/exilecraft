package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Grounds;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.*;
import com.cybersicilian.exile.rules.realm.model.*;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.SuccessionLaw;
import com.cybersicilian.exile.rules.realm.people.TraitTag;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Step 5: each title whose holder died passes by the dead holder's people's law (see {@link Heirs}). Passed-over kin
 * keep a claim; an ambitious claimant strong enough contests with a war. A title with no heir goes to the liege, or
 * a reeve's family takes the seat; a higher title with no heir dissolves. A house with nobody left ends; its
 * heirlooms stay in the hall of whoever took its seat, else they are lost.
 */
final class Succession {
    private Succession() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        Set<Integer> done = new HashSet<>();
        Set<HouseId> busy = new HashSet<>();
        Set<Integer> gone = new HashSet<>();
        for (Holding h : ix.s.holdings()) {
            if (h.holder().isEmpty() || done.contains(h.id().v())) continue;
            Person d = ix.person(h.holder().get());
            if (d != null && d.alive()) continue;
            if (d != null && ix.cultureOf(d.house()).law() == SuccessionLaw.PARTITION) {
                partition(x, d, done, busy, gone);
                continue;
            }
            done.add(h.id().v());
            Optional<Heirs.Pick> pick = d == null ? Optional.empty() : Heirs.pick(ix, h, d);
            if (pick.isPresent()) succeed(x, h, d, pick.get(), isPrimary(ix, h, d), busy);
            else vacant(x, h, d, gone);
        }
        endHouses(x);
    }

    private static boolean isPrimary(Index ix, Holding h, Person d) {
        return ix.heldBy(d.id()).stream().min(Comparator.comparing(Holding::rank).reversed()
                .thenComparing(Holding::id)).map(p -> p.id().equals(h.id())).orElse(false);
    }

    private static void partition(Ctx x, Person d, Set<Integer> done, Set<HouseId> busy,
                                  Set<Integer> gone) {
        Index ix = x.ix;
        List<Holding> held = ix.heldBy(d.id()).stream().sorted(Comparator.comparing(Holding::rank).reversed()
                .thenComparing(Holding::id)).toList();
        List<Person> kids = Heirs.eligible(ix, ix.children(d.id()));
        held.forEach(h -> done.add(h.id().v()));
        if (kids.isEmpty()) {
            for (Holding h : held) {
                Optional<Heirs.Pick> pick = Heirs.pick(ix, h, d);
                if (pick.isPresent()) succeed(x, h, d, pick.get(), h == held.get(0), busy);
                else vacant(x, h, d, gone);
            }
            return;
        }
        Holding primary = held.get(0);
        succeed(x, primary, d, new Heirs.Pick(kids.get(0), true, false), true, busy);
        for (int i = 1; i < held.size(); i++) {
            Holding h = held.get(i);
            Person heir = kids.size() == 1 ? kids.get(0) : kids.get(1 + (i - 1) % (kids.size() - 1));
            boolean demesne = h.liege().map(ix::holding).flatMap(Holding::holder).map(p -> p.equals(d.id()))
                    .orElse(true);
            if (heir != kids.get(0) && demesne && h.rank().compareTo(primary.rank()) < 0) {
                int rate = Tithe.rateFor(ix, primary, ix.culture(h.culture()));
                x.emit(new TitleSplit(x.head(Ctx.sal(40, h.rank()), ix.seat(h), heir.id().v(), h.id().v()),
                        h.id(), heir.id(), primary.id(), 10, rate));
            } else {
                succeed(x, h, d, new Heirs.Pick(heir, true, false), false, busy);
            }
        }
    }

    private static void succeed(Ctx x, Holding h, Person d, Heirs.Pick pick, boolean primary, Set<HouseId> busy) {
        Index ix = x.ix;
        Person heir = pick.heir();
        LandId seat = ix.seat(h);
        HeirSucceeded ev = x.emit(new HeirSucceeded(x.head(Ctx.sal(35, h.rank()), seat, heir.id().v(), d.id().v(),
                h.id().v()), h.id(), Optional.of(d.id()), d.house(), heir.id(), heir.house(), pick.law() ? 100 : 40,
                pick.viaMarriage(), primary));
        if (!heir.house().equals(d.house()) && ix.members(d.house()).stream().anyMatch(ix::adult)) {
            x.claim(d.house(), h.id(), Claim.Kind.BLOOD, 2, ev.cause());
        }
        contest(x, h, heir, ev, busy);
    }

    /**
     * Only an independent title is contested by war: its top after the fold is itself, held by the heir's house, so
     * the war is never moot. A claim on a vassal title waits for {@link Wars} to press it against the realm's house.
     */
    private static void contest(Ctx x, Holding h, Person heir, HeirSucceeded ev, Set<HouseId> busy) {
        Index ix = x.ix;
        if (h.liege().isPresent() || busy.contains(heir.house())) return;
        long backing = ix.power(ix.top(h));
        HouseId best = null;
        long bestPower = -1;
        for (Claim c : ix.s.claims()) {
            if (!c.on().equals(h.id()) || c.house().equals(heir.house()) || busy.contains(c.house())) continue;
            Optional<Person> ruler = ix.ruler(c.house());
            Optional<Holding> realm = ix.realm(c.house());
            // A claimant whose own ruler is dead is itself mid-succession and may not hold its realm after the fold.
            if (ruler.isEmpty() || realm.isEmpty() || !ruler.get().alive()) continue;
            if (!ruler.get().has(TraitTag.AMBITIOUS)) continue;
            if (x.player(c.house()) || x.rel().warOf(c.house()).isPresent()) continue;
            if (x.rel().allied(c.house(), heir.house())) continue;
            long p = ix.power(realm.get());
            if (p * 10 >= backing * 8 && p > bestPower) {
                best = c.house();
                bestPower = p;
            }
        }
        if (best == null) return;
        busy.add(best);
        busy.add(heir.house());
        LandId seat = ix.seat(h);
        Contested con = x.emit(new Contested(x.head(Ctx.sal(50, h.rank()), seat, List.of(ev.cause()), best.v(),
                heir.id().v(), h.id().v()), h.id(), best, heir.id()));
        x.grudge(best, heir.house(), Grudge.Tag.DISPUTED_HEIR, 40, ix.ruler(best).map(Person::id), con.cause(), seat);
        Wars.declare(x, best, heir.house(), h, War.Casus.CONTEST, con.cause());
    }

    private static void vacant(Ctx x, Holding h, Person d, Set<Integer> gone) {
        Index ix = x.ix;
        LandId seat = ix.seat(h);
        Optional<Holding> liege = h.liege().map(ix::holding);
        Optional<PersonId> liegeHolder = liege.flatMap(Holding::holder)
                .filter(p -> ix.person(p) != null && ix.person(p).alive());
        long dead = d == null ? -1 : d.id().v();
        if (liegeHolder.isPresent()) {
            x.emit(new HoldingChangedHands(x.head(Ctx.sal(40, h.rank()), seat, dead, h.id().v()), h.id(),
                    liegeHolder, h.liege(), 0, h.titheRatePermille(), 60, Why.LIEGE_TOOK));
        } else if (h.rank() == Rank.BARONY) {
            Person founder = raise(x, h, seat);
            x.emit(new HoldingChangedHands(x.head(Ctx.sal(40, h.rank()), seat, founder.id().v(), h.id().v()),
                    h.id(), Optional.of(founder.id()), h.liege().filter(l -> !gone.contains(l.v())), h.opinion(),
                    h.titheRatePermille(), 40, Why.ESCHEAT));
        } else {
            gone.add(h.id().v());
            x.emit(new Dissolved(x.head(Ctx.sal(50, h.rank()), seat, h.id().v()), h.id()));
        }
        if (d != null) {
            d.spouse().map(ix::person).filter(s -> !s.house().equals(d.house()))
                    .filter(s -> ix.house(s.house()).living())
                    .ifPresent(s -> x.claim(s.house(), h.id(), Claim.Kind.MARRIAGE, 1, x.events()
                            .get(x.events().size() - 1).cause()));
        }
    }

    /**
     * A reeve's family is raised to a house for the barony {@code h}: the founder, a spouse and a child, so the house
     * does not end with its founder (#1562). The caller hands the barony over.
     */
    static Person raise(Ctx x, Holding h, LandId seat) {
        Index ix = x.ix;
        Culture cu = ix.culture(h.culture());
        String key = cu.names().houseKey(x.pick(h.id().v(), 3, 1 << 16), houseKeys(x));
        House house = new House(new HouseId(x.newId()), cu.id(), key,
                Double.doubleToLongBits(x.roll(h.id().v(), 4)), false, x.turn, 0);
        Person.Sex sex = x.roll(h.id().v(), 5) < 0.5 ? Person.Sex.FEMALE : Person.Sex.MALE;
        PersonId fid = new PersonId(x.newId());
        // A reeve comes with a family (#1562): a lone founder's house ended within a generation more often than not.
        PersonId sid = new PersonId(x.newId());
        PersonId cid = new PersonId(x.newId());
        Person founder = new Person(fid, house.id(), x.name(cu, house.id(), fid.v(), List.of()).given(), 1,
                x.turn - x.t.adultTurns() - x.pick(h.id().v(), 6, 40), 0, sex, Optional.empty(), Optional.empty(),
                Optional.of(sid), EnumSet.of(Vitals.rolled(x, cu, h.id().v())), List.of(), Optional.empty());
        boolean wife = sex == Person.Sex.MALE;
        Person spouse = new Person(sid, house.id(), x.name(cu, house.id(), sid.v(), List.of()).given(), 1,
                x.turn - x.t.adultTurns() - x.pick(sid.v(), 6, 40), 0, wife ? Person.Sex.FEMALE : Person.Sex.MALE,
                Optional.empty(), Optional.empty(), Optional.of(fid), EnumSet.of(Vitals.rolled(x, cu, sid.v())),
                List.of(), Optional.empty());
        Person child = new Person(cid, house.id(), x.name(cu, house.id(), cid.v(), List.of()).given(), 1,
                x.turn - 4 - x.pick(cid.v(), 6, 40), 0,
                x.roll(cid.v(), 5) < 0.5 ? Person.Sex.FEMALE : Person.Sex.MALE,
                Optional.of(wife ? sid : fid), Optional.of(wife ? fid : sid), Optional.empty(),
                EnumSet.of(Vitals.rolled(x, cu, cid.v())), List.of(), Optional.empty());
        x.emit(new HouseRaised(x.head(40, seat, house.id().v(), founder.id().v()), house, founder));
        x.emit(new PersonBorn(x.head(5, seat, sid.v(), house.id().v()), spouse));
        x.emit(new PersonBorn(x.head(5, seat, cid.v(), spouse.sex() == Person.Sex.FEMALE ? sid.v() : fid.v(),
                spouse.sex() == Person.Sex.FEMALE ? fid.v() : sid.v()), child));
        return founder;
    }

    /** Every house name in use, ended houses and those raised earlier this step included. */
    private static Set<String> houseKeys(Ctx x) {
        Set<String> used = new HashSet<>();
        for (House h : x.ix.s.houses()) used.add(h.nameKey());
        for (var e : x.events()) if (e instanceof HouseRaised r) used.add(r.house().nameKey());
        return used;
    }

    private static void endHouses(Ctx x) {
        Index ix = x.ix;
        Set<Integer> raised = new HashSet<>();
        for (var e : x.events()) if (e instanceof HouseRaised r) raised.add(r.house().id().v());
        List<House> ending = ix.s.houses().stream().filter(h -> h.living() && !h.player()
                && !raised.contains(h.id().v()) && ix.members(h.id()).isEmpty()).toList();
        for (House h : ending) {
            LandId home = Vitals.home(ix, h.id());
            HouseEnded end = x.emit(new HouseEnded(x.head(45, home, h.id().v()), h.id()));
            Set<HouseId> gone = new HashSet<>();
            ending.forEach(o -> gone.add(o.id()));
            Optional<HouseId> seatHeir = ix.s.holdings().stream()
                    .filter(held -> ix.houseOf(held).equals(Optional.of(h.id())))
                    .sorted(Comparator.comparing(Holding::rank).reversed().thenComparing(Holding::id))
                    .map(held -> seatTakenBy(x, held)).flatMap(Optional::stream).findFirst()
                    .or(() -> kinHouse(ix, h))
                    .filter(k -> !gone.contains(k) && (raised.contains(k.v()) || ix.house(k).living()));
            LandId hoard = hoard(ix, h, home);
            for (Artifact a : ix.s.artifacts()) {
                if (!a.holder().equals(Optional.of(h.id()))) continue;
                boolean sealed = !hoard.equals(LandId.NONE) && seatHeir.isEmpty();
                Head head = x.head(40, sealed ? hoard : home, List.of(end.cause()), a.id().v());
                x.emit(new ArtifactMoved(sealed ? vault(x, h, hoard, head) : head, a.id(), seatHeir,
                        sealed ? Optional.of(hoard) : Optional.empty(), Loss.EXTINCTION));
            }
        }
    }

    /**
     * Where a house that dies out keeps its hoard: its home, else where it last lived or buried its dead (the last town
     * it built or crypt it dug; the town may be another's now, or a ruin).
     */
    private static LandId hoard(Index ix, House h, LandId home) {
        if (!home.equals(LandId.NONE)) return home;
        List<Site> built = ix.sites().builtBy(h.id()).stream()
                .filter(s -> s.settlement() || s.kind() == Site.Kind.TOMB).toList();
        return built.isEmpty() ? LandId.NONE : built.get(built.size() - 1).land();
    }

    /** A house that dies out with no heir seals its heirlooms in a vault on its hoard's land (in a cave there if any). */
    private static Head vault(Ctx x, House h, LandId home, Head head) {
        return x.place(new Site.Plan(Site.Kind.VAULT, home, Optional.empty(), Grounds.cave(x.ix.geo.land(home)),
                h.culture(), Optional.of(h.id())), head);
    }

    /**
     * Where an ended house's heirlooms go: the house that took its seat this step (its liege, or a reeve's family),
     * else the house its latest members married into or were born of; with neither, they are lost.
     */
    private static Optional<HouseId> seatTakenBy(Ctx x, Holding seat) {
        for (int i = x.events().size() - 1; i >= 0; i--) {
            switch (x.events().get(i)) {
                case HeirSucceeded s when s.holding().equals(seat.id()) -> {
                    return Optional.of(s.heirHouse());
                }
                case HoldingChangedHands c when c.holding().equals(seat.id()) -> {
                    return c.holder().flatMap(p -> houseOf(x, p));
                }
                default -> { }
            }
        }
        return Optional.empty();
    }

    private static Optional<HouseId> kinHouse(Index ix, House ended) {
        List<Person> line = ix.s.people().stream().filter(p -> p.house().equals(ended.id())).toList();
        for (int i = line.size() - 1; i >= 0; i--) {
            Person p = line.get(i);
            for (Optional<PersonId> k : List.of(p.spouse(), p.mother(), p.father())) {
                Optional<HouseId> h = k.map(ix::person).map(Person::house).filter(o -> !o.equals(ended.id()))
                        .filter(o -> ix.house(o).living());
                if (h.isPresent()) return h;
            }
        }
        return Optional.empty();
    }

    private static Optional<HouseId> houseOf(Ctx x, PersonId p) {
        Person known = x.ix.person(p);
        if (known != null) return Optional.of(known.house());
        return x.events().stream().filter(HouseRaised.class::isInstance).map(HouseRaised.class::cast)
                .filter(r -> r.founder().id().equals(p)).map(r -> r.house().id()).findFirst();
    }
}
