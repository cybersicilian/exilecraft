package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Contested;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.FactionFormed;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Usurped;
import com.cybersicilian.exile.rules.realm.model.Claim;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.people.TraitTag;
import com.cybersicilian.exile.rules.story.Lead.Casting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.cybersicilian.exile.rules.story.Role.*;

/**
 * Finds the leads the ledger offers from its feuds and titles: every wrong the history swore and never settled whose
 * parties still live, every claim, usurped title and vassals' rising that still stands, and every war still fought.
 * The history is read whole, as Dwarf Fortress's legends are: a grudge that has cooled in the realm's politics is
 * still a killer who lives and a son who remembers. {@link Legacies} finds the rest.
 */
final class Hooks {
    private Hooks() {
    }

    static List<Lead> find(StoryWorld w, Director.Config cfg) {
        List<Lead> out = new ArrayList<>();
        wrongs(w, cfg, out);
        claims(w, out);
        usurpations(w, out);
        risings(w, out);
        wars(w, out);
        Legacies.find(w, cfg, out);
        SiteLeads.find(w, cfg, out);
        Intrigues.find(w, cfg, out);
        return out;
    }

    static Ref.PersonRef ref(Person p) { return Ref.of(p.id()); }

    static Optional<Ref.TownRef> seatTown(StoryWorld w, HouseId h) {
        return w.seatTown(h).map(t -> Ref.of(t.id()));
    }

    static String pair(HouseId a, HouseId b) { return a.v() + ":" + b.v(); }

    static Hook hook(Hook.Kind k, Cause c) { return new Hook(k, c.eventId(), c.turn()); }

    /** The living holder of a title, if it has one. */
    static Optional<Person> holder(StoryWorld w, Holding h) {
        return h.holder().flatMap(w::person).filter(Person::alive);
    }

    /** The living holder of the title above this one. */
    static Optional<Person> liegeOf(StoryWorld w, Holding h) {
        return h.liege().map(w.ix::holding).flatMap(l -> holder(w, l));
    }

    private static void wrongs(StoryWorld w, Director.Config cfg, List<Lead> out) {
        for (Grudge g : w.wrongs()) {
            if (g.holder().equals(g.against())) continue;
            Optional<Person> patron = w.ruler(g.holder());
            Optional<Person> foe = w.ruler(g.against());
            if (patron.isEmpty() || foe.isEmpty()) continue;
            int weight = w.recency(g.sinceTurn()) + g.heat() / 4;
            switch (g.tag()) {
                case KIN_SLAIN -> kinSlain(w, g, patron.get(), foe.get(), 40 + weight, out);
                case SACKED -> sacked(w, cfg, g, patron.get(), foe.get(), 35 + weight, out);
                case BETRAYED -> betrayed(w, g, patron.get(), foe.get(), 40 + weight, out);
                case DISPUTED_HEIR -> w.event(g.cause().eventId(), Contested.class)
                        .map(ct -> w.ix.holding(ct.holding()))
                        .ifPresent(hd -> succession(w, hook(Hook.Kind.HEIR_DISPUTED, g.cause()), patron.get(), hd,
                                List.of(ArcShape.SUCCESSION, ArcShape.BETRAYAL), 35 + weight, out));
                case TAXED, BLED_IN_WAR -> unrest(w, g, patron.get(), foe.get(), 20 + weight, out);
            }
        }
    }

    /** The killer if the siege behind a death names a living one of the other house, else its ruler. */
    static Person slayer(StoryWorld w, Optional<SiegeSettled> siege, HouseId of, Person otherwise) {
        return siege.flatMap(SiegeSettled::victor).flatMap(w::person)
                .filter(p -> p.alive() && p.house().equals(of)).orElse(otherwise);
    }

    static Optional<SiegeSettled> siegeOf(StoryWorld w, RealmEvent e) {
        if (e instanceof SiegeSettled s) return Optional.of(s);
        return e.head().causes().stream().map(c -> w.event(c.eventId(), SiegeSettled.class))
                .flatMap(Optional::stream).findFirst();
    }

    private static void kinSlain(StoryWorld w, Grudge g, Person patron, Person foe, int weight, List<Lead> out) {
        Optional<PersonDied> d = w.event(g.cause().eventId(), PersonDied.class);
        Person target = slayer(w, d.flatMap(x -> siegeOf(w, x)), g.against(), foe);
        Casting k = new Casting().put(PATRON, ref(patron)).put(TARGET, ref(target))
                .put(FALLEN, d.map(x -> Ref.of(x.person())))
                .put(PLACE, d.flatMap(x -> w.at(x.where())).or(() -> w.at(g.against())))
                .put(HOME, seatTown(w, g.holder()));
        if (!k.has(PLACE)) return;
        boolean remorse = target.has(TraitTag.JUST) || target.has(TraitTag.HUMBLE) || target.has(TraitTag.PIOUS);
        out.add(new Lead(hook(Hook.Kind.KIN_SLAIN, g.cause()), Archetype.VENGEANCE,
                "feud:" + pair(g.holder(), g.against()), k.list(),
                remorse ? List.of(ArcShape.VENGEANCE, ArcShape.REDEMPTION) : List.of(ArcShape.VENGEANCE), weight));
    }

    /** A town sacked within memory that still stands asks the board for relief; else it is a matter of vengeance. */
    private static void sacked(StoryWorld w, Director.Config cfg, Grudge g, Person patron, Person foe, int weight,
                               List<Lead> out) {
        Optional<SiegeSettled> ss = w.event(g.cause().eventId(), SiegeSettled.class);
        Person target = slayer(w, ss, g.against(), foe);
        Hook hook = hook(Hook.Kind.TOWN_SACKED, g.cause());
        Optional<Ref.TownRef> town = ss.filter(s -> w.within(s.turn(), cfg.memoryYears()))
                .flatMap(s -> w.town(s.town())).map(t -> Ref.of(t.id()));
        if (town.isPresent()) {
            Casting k = new Casting().put(PATRON, ref(patron)).put(TARGET, ref(target)).put(TOWN, town.get())
                    .put(PLACE, ss.flatMap(s -> w.at(s.where()))).put(HOME, seatTown(w, g.holder()))
                    .put(LIEGE, w.realm(g.holder()).flatMap(r -> liegeOf(w, r))
                            .filter(p -> !p.house().equals(g.against())).map(Hooks::ref));
            if (!k.has(PLACE)) return;
            out.add(new Lead(hook, Archetype.BOARD, "town:" + town.get().v(), k.list(),
                    List.of(ArcShape.RESTORATION), weight));
            return;
        }
        Casting k = new Casting().put(PATRON, ref(patron)).put(TARGET, ref(target))
                .put(PLACE, ss.flatMap(s -> w.at(s.where())).or(() -> w.at(g.against())))
                .put(HOME, seatTown(w, g.holder()));
        if (!k.has(PLACE)) return;
        out.add(new Lead(hook, Archetype.VENGEANCE, "feud:" + pair(g.holder(), g.against()), k.list(),
                List.of(ArcShape.VENGEANCE), weight));
    }

    /** A broken pact: who knew is a third house's ruler, an ally of the breaker's where there is one. */
    private static void betrayed(StoryWorld w, Grudge g, Person patron, Person foe, int weight, List<Lead> out) {
        List<Person> allies = new ArrayList<>();
        List<Person> others = new ArrayList<>();
        for (House h : w.s.houses()) {
            if (h.id().equals(g.holder()) || h.id().equals(g.against())) continue;
            Optional<Person> r = w.ruler(h.id());
            if (r.isEmpty()) continue;
            boolean allied = w.s.pacts().stream().anyMatch(p -> p.between(h.id(), g.against()));
            (allied ? allies : others).add(r.get());
        }
        List<Person> pool = allies.isEmpty() ? others : allies;
        if (pool.isEmpty()) return;
        Person witness = pool.get(Dice.pick(w.c.seed(), 0, 9101, g.id().v(), 0, pool.size()));
        Casting k = new Casting().put(PATRON, ref(patron)).put(TARGET, ref(foe)).put(WITNESS, ref(witness))
                .put(PLACE, w.at(g.against())).put(HOME, seatTown(w, g.holder()));
        if (!k.has(PLACE)) return;
        boolean first = g.holder().compareTo(g.against()) < 0;
        out.add(new Lead(hook(Hook.Kind.PACT_BROKEN, g.cause()), Archetype.INVESTIGATION,
                "pact:" + (first ? pair(g.holder(), g.against()) : pair(g.against(), g.holder())), k.list(),
                List.of(ArcShape.INVESTIGATION, ArcShape.BETRAYAL), weight));
    }

    /** Vassals against a hard liege, while the liege is still theirs. */
    private static void unrest(StoryWorld w, Grudge g, Person patron, Person foe, int weight, List<Lead> out) {
        Optional<Holding> realm = w.realm(g.holder());
        Optional<Person> liege = realm.flatMap(r -> liegeOf(w, r)).filter(p -> p.house().equals(g.against()));
        if (liege.isEmpty()) return;
        rising(w, hook(Hook.Kind.HARD_LIEGE, g.cause()), patron, liege.get(), realm.get(), weight, out);
    }

    private static void rising(StoryWorld w, Hook hook, Person patron, Person liege, Holding vassal, int weight,
                               List<Lead> out) {
        Casting k = new Casting().put(PATRON, ref(patron)).put(TARGET, ref(liege))
                .put(TOWN, seatTown(w, liege.house())).put(PLACE, w.at(liege.house()))
                .put(HOME, w.ix.seatTown(vassal).map(t -> Ref.of(t.id())));
        if (!k.has(TOWN) || !k.has(PLACE)) return;
        out.add(new Lead(hook, Archetype.UNREST, "liege:" + patron.house().v(), k.list(),
                List.of(ArcShape.RESTORATION, ArcShape.BETRAYAL), weight));
    }

    /** A vassals' faction the history formed, while its liege and a member still stand as liege and vassal. */
    private static void risings(StoryWorld w, List<Lead> out) {
        Map<Integer, FactionFormed> latest = new HashMap<>();
        for (RealmEvent e : w.history()) if (e instanceof FactionFormed f) latest.put(f.liege().v(), f);
        latest.values().stream().sorted((a, b) -> Long.compare(a.id(), b.id())).forEach(f -> {
            Holding liege = w.ix.holding(f.liege());
            Optional<Person> lord = liege == null ? Optional.empty() : holder(w, liege);
            if (lord.isEmpty()) return;
            for (HoldingId m : f.members()) {
                Holding v = w.ix.holding(m);
                if (v == null || !v.liege().filter(f.liege()::equals).isPresent()) continue;
                Optional<Person> p = holder(w, v).filter(x -> !x.house().equals(lord.get().house()));
                if (p.isEmpty()) continue;
                rising(w, new Hook(Hook.Kind.HARD_LIEGE, f.id(), f.turn()), p.get(), lord.get(), v,
                        25 + w.recency(f.turn()), out);
                return;
            }
        });
    }

    /** A house's claim on a title another house holds. */
    static void succession(StoryWorld w, Hook hook, Person patron, Holding hd, List<ArcShape> shapes, int weight,
                           List<Lead> out) {
        if (hd == null) return;
        Optional<Person> holder = holder(w, hd).filter(p -> !p.house().equals(patron.house()));
        if (holder.isEmpty()) return;
        Optional<Person> liege = liegeOf(w, hd)
                .filter(p -> !p.house().equals(patron.house()) && !p.id().equals(holder.get().id()));
        Casting k = new Casting().put(PATRON, ref(patron)).put(HOLDER, ref(holder.get())).put(GOAL, Ref.of(hd.id()))
                .put(TOWN, w.ix.seatTown(hd).map(t -> Ref.of(t.id()))).put(PLACE, w.at(w.ix.seat(hd)))
                .put(LIEGE, liege.map(Hooks::ref));
        if (!k.has(PLACE)) return;
        out.add(new Lead(hook, Archetype.SUCCESSION, "title:" + hd.id().v() + ":" + patron.house().v(), k.list(),
                shapes, weight));
    }

    private static void claims(StoryWorld w, List<Lead> out) {
        for (Claim c : w.s.claims()) {
            Optional<Person> patron = w.ruler(c.house());
            if (patron.isEmpty()) continue;
            List<ArcShape> shapes = switch (c.kind()) {
                case LOST -> List.of(ArcShape.EXILE_AND_RETURN, ArcShape.SUCCESSION);
                case BLOOD -> List.of(ArcShape.SUCCESSION, ArcShape.INHERITANCE);
                case MARRIAGE -> List.of(ArcShape.SUCCESSION, ArcShape.BETRAYAL);
                case DE_JURE -> List.of(ArcShape.RESTORATION, ArcShape.SUCCESSION);
                case FORGED -> List.of(ArcShape.BETRAYAL, ArcShape.SUCCESSION);
                case TRIBUTE -> List.of(ArcShape.BETRAYAL, ArcShape.RESTORATION);
            };
            succession(w, hook(Hook.Kind.CLAIM, c.cause()), patron.get(), w.ix.holding(c.on()), shapes,
                    20 + 10 * c.strength() + w.recency(c.sinceTurn()), out);
        }
    }

    /** A title taken from its holder, while the deposed house lives and another holds it. */
    private static void usurpations(StoryWorld w, List<Lead> out) {
        for (RealmEvent e : w.history()) {
            if (!(e instanceof Usurped u) || u.from().isEmpty()) continue;
            Optional<Person> patron = w.houseOf(u.from().get()).flatMap(w::ruler);
            if (patron.isEmpty()) continue;
            succession(w, new Hook(Hook.Kind.USURPED, u.id(), u.turn()), patron.get(), w.ix.holding(u.title().id()),
                    List.of(ArcShape.EXILE_AND_RETURN, ArcShape.BETRAYAL), 35 + w.recency(u.turn()), out);
        }
    }

    private static void wars(StoryWorld w, List<Lead> out) {
        for (War x : w.s.wars()) {
            Optional<Person> att = w.ruler(x.attacker());
            Optional<Person> def = w.ruler(x.defender());
            Holding goal = w.ix.holding(x.goal());
            if (att.isEmpty() || def.isEmpty() || goal == null) continue;
            Casting k = new Casting().put(PATRON, ref(def.get())).put(ATTACKER, ref(att.get()))
                    .put(DEFENDER, ref(def.get())).put(GOAL, Ref.of(goal.id())).put(WAR, Ref.of(x.id()))
                    .put(TOWN, w.ix.seatTown(goal).map(t -> Ref.of(t.id()))).put(PLACE, w.at(w.ix.seat(goal)));
            if (!k.has(TOWN) || !k.has(PLACE)) continue;
            List<ArcShape> shapes = switch (x.casus()) {
                case CLAIM, CONTEST -> List.of(ArcShape.SUCCESSION);
                case REVOLT -> List.of(ArcShape.BETRAYAL, ArcShape.RESTORATION);
                case CONQUEST, HOSTILITY -> List.of(ArcShape.VENGEANCE, ArcShape.RESTORATION);
            };
            out.add(new Lead(new Hook(Hook.Kind.WAR, x.cause().eventId(), x.startTurn()), Archetype.WAR_LINE,
                    "war:" + x.id().v(), k.list(), shapes, 70 + Math.abs(x.score()) / 5));
        }
    }
}
