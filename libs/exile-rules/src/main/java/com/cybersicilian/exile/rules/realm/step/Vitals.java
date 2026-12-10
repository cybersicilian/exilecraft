package com.cybersicilian.exile.rules.realm.step;

import com.cybersicilian.exile.rules.realm.calc.Grounds;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.Power;
import com.cybersicilian.exile.rules.realm.event.Head;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Drifted;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonBorn;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.Shock;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Step 1: players' deeds ({@link PlayerDeeds}), deaths (age, plague, flood, the Starfall), births, novices for landless
 * orders, and folding the long dead.
 */
final class Vitals {
    private Vitals() {
    }

    static void run(Ctx x) {
        Index ix = x.ix;
        Set<Integer> dying = new HashSet<>(PlayerDeeds.run(x));
        for (Holding h : ix.s.holdings()) {
            if (h.holder().isEmpty() || h.lands().isEmpty()) continue;
            LandId seat = ix.seat(h);
            for (Shock sh : ix.w.shocks()) {
                if (sh.kind() != Shock.Kind.STARFALL || !sh.covers(seat)) continue;
                PersonId p = h.holder().get();
                if (ix.seated(p)) continue;
                if (x.roll(h.id().v(), 7) * 1000 < sh.severity() && dying.add(p.v())) {
                    Head head = x.head(60, seat, p.v(), h.id().v());
                    x.emit(new PersonDied(crypt(x, ix.person(p).house(), head), p, Death.STARFALL));
                }
            }
        }
        for (Person p : ix.s.people()) {
            if (!p.alive() || dying.contains(p.id().v()) || ix.seated(p.id())) continue;
            double q = Power.deathChance(p.age(x.turn));
            LandId home = home(ix, p.house());
            int plague = 0;
            int flood = 0;
            for (Shock sh : ix.w.shocks()) {
                if (!sh.covers(home)) continue;
                if (sh.kind() == Shock.Kind.PLAGUE) plague += sh.severity();
                if (sh.kind() == Shock.Kind.FLOOD) flood += sh.severity();
            }
            double total = q + (plague + flood) / 1000.0;
            double r = x.roll(p.id().v(), 1);
            if (r < total) {
                dying.add(p.id().v());
                boolean holds = !ix.heldBy(p.id()).isEmpty();
                Death d = r < q ? Death.AGE : r < q + plague / 1000.0 ? Death.PLAGUE : Death.FLOOD;
                Head head = x.head(holds ? 40 : 10, home, p.id().v(), p.house().v());
                x.emit(new PersonDied(holds ? crypt(x, p.house(), head) : lodged(ix, p.house(), head), p.id(), d));
            }
        }
        for (Person mother : ix.s.people()) births(x, mother, dying);
        for (House h : ix.s.houses()) novices(x, h, dying);
        List<PersonId> folded = new ArrayList<>();
        for (Person p : ix.s.people()) {
            if (!p.alive() && p.diedTurn() <= x.turn - x.t.lineageAfter() && ix.heldBy(p.id()).isEmpty()) {
                folded.add(p.id());
            }
        }
        if (!folded.isEmpty()) x.emit(new Drifted(x.head(0, LandId.NONE), List.of(), List.of(), folded));
    }

    private static void births(Ctx x, Person m, Set<Integer> dying) {
        Index ix = x.ix;
        if (!m.alive() || m.sex() != Person.Sex.FEMALE || m.spouse().isEmpty() || dying.contains(m.id().v())) return;
        int age = m.age(x.turn);
        if (age < 72 || age > 168) return;
        Person f = ix.person(m.spouse().get());
        if (f == null || !f.alive() || dying.contains(f.id().v())) return;
        HouseId house = childHouse(ix, m, f);
        Culture cu = ix.cultureOf(house);
        long kids = ix.children(m.id()).stream().filter(k -> k.father().equals(Optional.of(f.id()))).count();
        if (kids >= cu.maxChildren()) return;
        int fed = ix.realm(house).flatMap(ix::seatTown).map(TownView::fedPermille).orElse(900);
        if (x.roll(m.id().v(), 2) * 1_000_000 >= (double) cu.fertility() * fed) return;
        Set<TraitTag> traits = EnumSet.noneOf(TraitTag.class);
        inherit(x, m, 3, traits);
        inherit(x, f, 4, traits);
        traits.add(rolled(x, cu, m.id().v()));
        Person.Sex sex = x.roll(m.id().v(), 6) < 0.5 ? Person.Sex.FEMALE : Person.Sex.MALE;
        PersonId cid = new PersonId(x.newId());
        Ctx.Name name = x.name(cu, house, cid.v(), regnal(x, house, m, f));
        Person child = new Person(cid, house, name.given(), name.ordinal(), x.turn, 0, sex, Optional.of(m.id()),
                Optional.of(f.id()), Optional.empty(), traits, List.of(), Optional.empty());
        x.emit(new PersonBorn(lodged(ix, house, x.head(5, home(ix, house), child.id().v(), m.id().v(), f.id().v())),
                child));
    }

    /**
     * A titled couple sometimes names a child for a dead parent or grandparent of the child's own house (a regnal
     * name, which carries an ordinal); seeded, so the same season names the same way.
     */
    private static List<String> regnal(Ctx x, HouseId house, Person m, Person f) {
        Index ix = x.ix;
        boolean titled = !ix.heldBy(m.id()).isEmpty() || !ix.heldBy(f.id()).isEmpty();
        if (!titled || x.roll(m.id().v(), 10) * 1000 >= x.t.regnalPermille()) return List.of();
        List<String> out = new ArrayList<>();
        for (Person parent : List.of(f, m)) {
            for (Optional<PersonId> up : List.of(parent.father(), parent.mother())) {
                Person a = up.map(ix::person).orElse(null);
                if (a != null && !a.alive() && a.house().equals(house)) out.add(a.given());
            }
        }
        if (out.isEmpty()) return out;
        int k = x.pick(m.id().v(), 11, out.size());
        List<String> rotated = new ArrayList<>(out.subList(k, out.size()));
        rotated.addAll(out.subList(0, k));
        return rotated;
    }

    /** A landless order (Starwatch) takes in a novice when it runs short of adults. */
    private static void novices(Ctx x, House h, Set<Integer> dying) {
        Culture cu = x.ix.culture(h.culture());
        if (cu.landed() || !h.living()) return;
        long adults = x.ix.members(h.id()).stream()
                .filter(p -> x.ix.adult(p) && !dying.contains(p.id().v())).count();
        if (adults >= 3 || adults == 0) return;
        Set<TraitTag> traits = EnumSet.of(rolled(x, cu, h.id().v()));
        Person.Sex sex = x.roll(h.id().v(), 9) < 0.5 ? Person.Sex.FEMALE : Person.Sex.MALE;
        PersonId pid = new PersonId(x.newId());
        Ctx.Name name = x.name(cu, h.id(), pid.v(), List.of());
        Person p = new Person(pid, h.id(), name.given(), name.ordinal(), x.turn - x.t.adultTurns(), 0, sex,
                Optional.empty(),
                Optional.empty(), Optional.empty(), traits, List.of(), Optional.empty());
        x.emit(new PersonBorn(lodged(x.ix, h.id(), x.head(5, home(x.ix, h.id()), p.id().v(), h.id().v())), p));
    }

    /** Children join the parent whose house holds land; if both or neither do, the father's. */
    private static HouseId childHouse(Index ix, Person m, Person f) {
        boolean mLanded = ix.realm(m.house()).isPresent();
        boolean fLanded = ix.realm(f.house()).isPresent();
        return mLanded && !fLanded ? m.house() : f.house();
    }

    private static void inherit(Ctx x, Person parent, int salt, Set<TraitTag> into) {
        if (parent.traits().isEmpty()) return;
        List<TraitTag> ts = List.copyOf(parent.traits());
        into.add(ts.get(x.pick(parent.id().v(), salt, ts.size())));
    }

    static TraitTag rolled(Ctx x, Culture cu, long subject) {
        int total = cu.rulerTraitWeights().values().stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) return TraitTag.values()[x.pick(subject, 5, TraitTag.values().length)];
        int r = x.pick(subject, 5, total);
        for (Map.Entry<TraitTag, Integer> e : cu.rulerTraitWeights().entrySet()) {
            r -= e.getValue();
            if (r < 0) return e.getKey();
        }
        return cu.rulerTraitWeights().lastKey();
    }

    /**
     * A title-holder is buried in the house's crypt on the land they died in (a cave there if it has one, else by the
     * settlement), dug by the first death that needs it.
     */
    static Head crypt(Ctx x, HouseId house, Head h) {
        if (h.where().equals(LandId.NONE)) return h;
        Land land = x.ix.geo.land(h.where());
        return x.place(new Site.Plan(Site.Kind.TOMB, land.id(), Optional.empty(), Grounds.cave(land),
                x.ix.house(house).culture(), Optional.of(house)), h);
    }

    /** Where a house lives: its realm's seat, else its order's house or its exiles' camp, else nowhere. */
    static LandId home(Index ix, HouseId house) {
        return ix.realm(house).map(ix::seat).or(() -> lodging(ix, house).map(Site::land)).orElse(LandId.NONE);
    }

    /** A landless house's own place: its order's house, else its exiles' camp. */
    static Optional<Site> lodging(Index ix, HouseId house) {
        if (ix.realm(house).isPresent()) return Optional.empty();
        return ix.sites().of(house, Site.Kind.ORDER_HOUSE).or(() -> ix.sites().of(house, Site.Kind.CAMP));
    }

    /** A head for an event of a house's own life: at its lodging when it has one, else where {@code home} put it. */
    static Head lodged(Index ix, HouseId house, Head h) {
        return lodging(ix, house).map(h::at).orElse(h);
    }
}
