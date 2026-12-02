package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ArtifactMoved;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.EpithetEarned;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HouseEnded;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.HouseRaised;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Grudge;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.people.Culture;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.story.Lead.Casting;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.cybersicilian.exile.rules.story.Hooks.ref;
import static com.cybersicilian.exile.rules.story.Hooks.seatTown;
import static com.cybersicilian.exile.rules.story.Role.*;

/**
 * Finds the leads the history left behind it: heirlooms lost or taken, a fallen house's blood in a living one, figures
 * of note and the children of the war dead, and the standing offers of peoples who deal with players.
 */
final class Legacies {
    private Legacies() {
    }

    static void find(StoryWorld w, Director.Config cfg, List<Lead> out) {
        heirlooms(w, out);
        townsInNeed(w, out);
        sackedTowns(w, cfg, out);
        fallenHouses(w, out);
        figures(w, out);
        orphans(w, out);
        sackers(w, out);
        founders(w, out);
        bargains(w, cfg, out);
    }

    /** The lord of the land a town stands in now. */
    private static Optional<Person> lordOf(StoryWorld w, LandId land) {
        return w.ix.realmHouse(land).flatMap(w::ruler);
    }

    /** A town short of food: fed under this, permille, or stores for fewer days than {@link #LOW_STORES}. */
    private static final int HUNGRY = 700;
    private static final int LOW_STORES = 5;

    /** The board given a reason: a hungry town's lord asks for relief (R2, R3). */
    private static void townsInNeed(StoryWorld w, List<Lead> out) {
        for (TownView t : w.w.towns()) {
            if (t.fedPermille() >= HUNGRY && t.stockDays() >= LOW_STORES) continue;
            Optional<Person> lord = lordOf(w, t.land());
            if (lord.isEmpty()) continue;
            board(w, new Hook(Hook.Kind.TOWN_IN_NEED, -1, w.turn()), lord.get(), t.id(), Optional.empty(),
                    45 + (HUNGRY - Math.min(HUNGRY, t.fedPermille())) / 20, out);
        }
    }

    private static void board(StoryWorld w, Hook hook, Person lord, TownId town,
                              Optional<HouseId> wrongedBy, int weight, List<Lead> out) {
        Casting k = new Casting().put(PATRON, ref(lord)).put(TOWN, Ref.of(town))
                .put(PLACE, w.town(town).flatMap(t -> w.at(t.land())))
                .put(HOME, seatTown(w, lord.house()).filter(t -> t.v() != town.v()))
                .put(LIEGE, w.realm(lord.house()).flatMap(r -> Hooks.liegeOf(w, r)).map(Hooks::ref))
                .put(TARGET, wrongedBy.flatMap(w::ruler).filter(p -> !p.house().equals(lord.house())).map(Hooks::ref));
        if (!k.has(PLACE)) return;
        out.add(new Lead(hook, Archetype.BOARD, "town:" + town.v(), k.list(), List.of(ArcShape.RESTORATION), weight));
    }

    /** A town sacked within living memory that still stands, as its lord now asks the board for it. */
    private static void sackedTowns(StoryWorld w, Director.Config cfg, List<Lead> out) {
        Map<Integer, SiegeSettled> last = new LinkedHashMap<>();
        for (RealmEvent e : w.history()) {
            if (e instanceof SiegeSettled ss && ss.outcome() == RealmEvent.Outcome.SACKED
                    && w.within(ss.turn(), cfg.memoryYears())) {
                last.put(ss.town().v(), ss);
            }
        }
        for (SiegeSettled ss : last.values()) {
            Optional<Person> lord = w.town(ss.town()).flatMap(t -> lordOf(w, t.land()));
            if (lord.isEmpty()) continue;
            board(w, new Hook(Hook.Kind.TOWN_SACKED, ss.id(), ss.turn()), lord.get(), ss.town(),
                    Optional.of(new HouseId((int) (long) ss.figures().get(0))), 25 + w.recency(ss.turn()), out);
        }
    }

    /**
     * An heirloom lost in a land is asked back by the last living house that held it, or sought by the lord of the
     * land it lies in; one held by a house that took it is asked back by the last living house that had it before.
     */
    private static void heirlooms(StoryWorld w, List<Lead> out) {
        for (Artifact a : w.s.artifacts()) {
            if (a.life().isEmpty()) continue;
            Optional<HouseId> cur = a.holder();
            List<HouseId> hs = w.holders(a.id());
            Optional<HouseId> former = Optional.empty();
            for (int i = hs.size() - 1; i >= 0 && former.isEmpty(); i--) {
                HouseId h = hs.get(i);
                if (!cur.map(h::equals).orElse(false) && w.ruler(h).isPresent()) former = Optional.of(h);
            }
            Optional<ArtifactMoved> mv = w.lastMove(a.id());
            int weight = 25 + (a.form() == Artifact.Form.CROWN ? 10 : 0)
                    + w.recency(a.life().get(a.life().size() - 1).turn());
            Hook.Kind kind = cur.isEmpty() ? Hook.Kind.HEIRLOOM_LOST : Hook.Kind.HEIRLOOM_TAKEN;
            Hook hook = Hooks.hook(kind, a.life().get(a.life().size() - 1));
            Casting k = new Casting().put(PRIZE, Ref.of(a.id()));
            List<ArcShape> shapes;
            if (cur.isEmpty()) {
                Optional<LandId> lies = a.lostAt().or(() -> mv.map(RealmEvent::where))
                        .filter(l -> w.land(l).isPresent());
                Optional<HouseId> asker = former
                        .or(() -> lies.flatMap(w.ix::realmHouse).filter(h -> w.ruler(h).isPresent()));
                if (lies.isEmpty() || asker.isEmpty()) continue;
                k.put(PATRON, ref(w.ruler(asker.get()).orElseThrow())).put(PLACE, w.at(lies.get()))
                        .put(HOME, seatTown(w, asker.get()));
                shapes = former.isPresent() ? List.of(ArcShape.RESTORATION)
                        : List.of(ArcShape.INHERITANCE, ArcShape.RESTORATION);
            } else {
                Optional<Person> rival = w.ruler(cur.get());
                if (former.isEmpty() || rival.isEmpty()) continue;
                k.put(PATRON, ref(w.ruler(former.get()).orElseThrow())).put(RIVAL, ref(rival.get()))
                        .put(PLACE, w.at(cur.get())).put(HOME, seatTown(w, former.get()));
                shapes = mv.filter(m -> m.how() == RealmEvent.Loss.PLUNDERED).isPresent()
                        ? List.of(ArcShape.VENGEANCE, ArcShape.RESTORATION)
                        : List.of(ArcShape.RESTORATION, ArcShape.BETRAYAL);
            }
            if (!k.has(PLACE)) continue;
            out.add(new Lead(hook, Archetype.RECOVERY, "heirloom:" + a.id().v(), k.list(), shapes, weight));
        }
    }

    private static boolean fromHouse(StoryWorld w, Optional<PersonId> parent, HouseId h) {
        return parent.flatMap(w::houseOf).filter(h::equals).isPresent();
    }

    /** A fallen house's blood in a living one: its eldest adult with a parent of that house, and its old seat. */
    private static void fallenHouses(StoryWorld w, List<Lead> out) {
        for (RealmEvent e : w.history()) {
            if (!(e instanceof HouseEnded he)) continue;
            Optional<Person> heir = w.s.people().stream()
                    .filter(p -> p.alive() && w.ix.adult(p) && w.living(p.house()) && !p.house().equals(he.house()))
                    .filter(p -> fromHouse(w, p.mother(), he.house()) || fromHouse(w, p.father(), he.house()))
                    .min(Comparator.comparingInt(Person::bornTurn).thenComparing(Person::id));
            Optional<Holding> seat = w.ix.barony(he.where());
            Optional<Person> holder = seat.flatMap(s -> Hooks.holder(w, s))
                    .filter(p -> heir.isPresent() && !p.house().equals(heir.get().house()));
            if (heir.isEmpty() || holder.isEmpty()) continue;
            Optional<Ref.ArtifactRef> prize = w.s.artifacts().stream().filter(a -> a.holder().isPresent())
                    .filter(a -> w.lastMove(a.id()).filter(m -> m.how() == RealmEvent.Loss.EXTINCTION).isPresent())
                    .filter(a -> w.holders(a.id()).contains(he.house()))
                    .filter(a -> !a.holder().get().equals(heir.get().house()))
                    .map(a -> Ref.of(a.id())).findFirst();
            Optional<Person> liege = Hooks.liegeOf(w, seat.get())
                    .filter(p -> !p.house().equals(heir.get().house()) && !p.id().equals(holder.get().id()));
            Casting k = new Casting().put(PATRON, ref(heir.get())).put(HEIR, ref(heir.get()))
                    .put(HOLDER, ref(holder.get())).put(GOAL, Ref.of(seat.get().id())).put(PLACE, w.at(he.where()))
                    .put(TOWN, w.ix.seatTown(seat.get()).map(t -> Ref.of(t.id()))).put(PRIZE, prize)
                    .put(LIEGE, liege.map(Hooks::ref));
            if (!k.has(PLACE)) continue;
            out.add(new Lead(new Hook(Hook.Kind.HOUSE_ENDED, he.id(), he.turn()), Archetype.INHERITANCE,
                    "blood:" + he.house().v(), k.list(), List.of(ArcShape.INHERITANCE, ArcShape.EXILE_AND_RETURN),
                    40 + w.recency(he.turn())));
        }
    }

    /**
     * A living figure of note (one with an epithet) and the latest unsettled wrong between their house and another:
     * a wrong their house did makes an arc of atonement, one it suffered an arc of standing firm.
     */
    private static void figures(StoryWorld w, List<Lead> out) {
        for (RealmEvent e : w.history()) {
            if (!(e instanceof EpithetEarned ee)) continue;
            Optional<Person> fig = w.person(ee.person()).filter(p -> p.alive() && w.living(p.house()));
            if (fig.isEmpty()) continue;
            HouseId mine = fig.get().house();
            Optional<Grudge> wrong = w.wrongs().stream()
                    .filter(g -> g.against().equals(mine) || g.holder().equals(mine))
                    .filter(g -> !g.holder().equals(g.against()))
                    .filter(g -> w.ruler(g.against().equals(mine) ? g.holder() : g.against()).isPresent())
                    .max(Comparator.comparingInt(Grudge::sinceTurn).thenComparing(Grudge::id));
            if (wrong.isEmpty()) continue;
            boolean didIt = wrong.get().against().equals(mine);
            HouseId other = didIt ? wrong.get().holder() : wrong.get().against();
            Casting k = new Casting().put(PATRON, ref(fig.get())).put(FIGURE, ref(fig.get()))
                    .put(TARGET, ref(w.ruler(other).orElseThrow())).put(PLACE, w.at(other))
                    .put(HOME, seatTown(w, mine));
            if (!k.has(PLACE)) continue;
            out.add(new Lead(new Hook(Hook.Kind.EPITHET, ee.id(), ee.turn()), Archetype.FIGURE_ARC,
                    "figure:" + fig.get().id().v(), k.list(),
                    didIt ? List.of(ArcShape.REDEMPTION) : List.of(ArcShape.RESTORATION, ArcShape.VENGEANCE),
                    45 + w.recency(ee.turn())));
        }
    }

    /** A grown child of someone slain in war, while the one who slew them lives: the wronged figure's arc. */
    private static void orphans(StoryWorld w, List<Lead> out) {
        for (RealmEvent e : w.history()) {
            if (!(e instanceof PersonDied d) || d.death() != RealmEvent.Death.WAR) continue;
            Optional<HouseId> theirs = w.houseOf(d.person());
            Optional<Person> killer = Hooks.siegeOf(w, d).flatMap(s -> s.victor()).flatMap(w::person)
                    .filter(p -> p.alive() && w.living(p.house()) && theirs.filter(p.house()::equals).isEmpty());
            if (killer.isEmpty()) continue;
            for (Person c : w.ix.children(d.person())) {
                if (!c.alive() || !w.ix.adult(c) || !w.living(c.house()) || c.house().equals(killer.get().house())) {
                    continue;
                }
                Casting k = new Casting().put(PATRON, ref(c)).put(FIGURE, ref(c)).put(TARGET, ref(killer.get()))
                        .put(FALLEN, Ref.of(d.person())).put(PLACE, w.at(killer.get().house()))
                        .put(HOME, seatTown(w, c.house()));
                if (!k.has(PLACE)) continue;
                out.add(new Lead(new Hook(Hook.Kind.PARENT_SLAIN, d.id(), d.turn()), Archetype.FIGURE_ARC,
                        "figure:" + c.id().v(), k.list(), List.of(ArcShape.VENGEANCE, ArcShape.RESTORATION),
                        35 + w.recency(d.turn())));
            }
        }
    }

    /** One who sacked a town that still stands, while its lord now is of another house: an arc of atonement. */
    private static void sackers(StoryWorld w, List<Lead> out) {
        for (RealmEvent e : w.history()) {
            if (!(e instanceof SiegeSettled ss) || ss.outcome() == RealmEvent.Outcome.HELD) continue;
            Optional<Person> fig = ss.victor().flatMap(w::person).filter(p -> p.alive() && w.living(p.house()));
            Optional<TownView> town = w.town(ss.town());
            Optional<Person> lord = town.flatMap(t -> lordOf(w, t.land()))
                    .filter(l -> fig.isPresent() && !l.house().equals(fig.get().house()));
            if (lord.isEmpty()) continue;
            Casting k = new Casting().put(PATRON, ref(fig.get())).put(FIGURE, ref(fig.get()))
                    .put(TARGET, ref(lord.get())).put(TOWN, Ref.of(ss.town())).put(PLACE, w.at(town.get().land()))
                    .put(HOME, seatTown(w, fig.get().house()));
            if (!k.has(PLACE)) continue;
            out.add(new Lead(new Hook(Hook.Kind.TOWN_SACKED, ss.id(), ss.turn()), Archetype.FIGURE_ARC,
                    "figure:" + fig.get().id().v(), k.list(), List.of(ArcShape.REDEMPTION), 40 + w.recency(ss.turn())));
        }
    }

    /**
     * The founder of a house raised on a masterless seat, still living: a lord of no birth, whose arc is to be
     * accepted. A match is the nearest house of a people theirs marries; the old house's lost heirloom, if it lies
     * somewhere, is the third road.
     */
    private static void founders(StoryWorld w, List<Lead> out) {
        for (RealmEvent e : w.history()) {
            if (!(e instanceof HouseRaised hr)) continue;
            HouseId mine = hr.house().id();
            Optional<Person> fig = w.person(hr.founder().id()).filter(p -> p.alive() && w.living(mine));
            if (fig.isEmpty()) continue;
            LandId seat = w.home(mine);
            Culture culture = w.ix.cultureOf(mine);
            Optional<Person> match = w.s.houses().stream()
                    .filter(h -> h.living() && !h.id().equals(mine) && w.ruler(h.id()).isPresent())
                    .filter(h -> culture.marries(w.ix.culture(h.culture())) && w.land(w.home(h.id())).isPresent())
                    .min(Comparator.comparingInt((House h) -> w.ix.geo.hops(seat, w.home(h.id())))
                            .thenComparing(House::id))
                    .flatMap(h -> w.ruler(h.id()));
            Optional<HouseId> old = w.history().stream()
                    .filter(x -> x instanceof HouseEnded he && he.where().equals(seat) && he.turn() <= hr.turn())
                    .map(x -> ((HouseEnded) x).house()).reduce((a, b) -> b);
            Optional<Ref.ArtifactRef> relic = old.flatMap(o -> w.s.artifacts().stream()
                    .filter(a -> a.holder().isEmpty() && a.lostAt().isPresent() && w.holders(a.id()).contains(o))
                    .map(a -> Ref.of(a.id())).findFirst());
            Casting k = new Casting().put(PATRON, ref(fig.get())).put(FIGURE, ref(fig.get()))
                    .put(TARGET, match.map(Hooks::ref)).put(TOWN, seatTown(w, mine)).put(PLACE, w.at(seat))
                    .put(GOAL, w.realm(mine).map(r -> Ref.of(r.id()))).put(PRIZE, relic);
            if (!k.has(TARGET) || !k.has(TOWN) || !k.has(PLACE) || !k.has(GOAL)) continue;
            out.add(new Lead(new Hook(Hook.Kind.HOUSE_RAISED, hr.id(), hr.turn()), Archetype.FIGURE_ARC,
                    "figure:" + fig.get().id().v(), k.list(), List.of(ArcShape.SUCCESSION, ArcShape.RESTORATION),
                    30 + w.recency(hr.turn())));
        }
    }

    /**
     * A people who deal with players offers its relic (or, holding none, a plot in its land and coin from its seat)
     * for a deed against its enemy: a house it is at war with, the house it last swore a wrong on, or the strongest
     * house of a people it is always at odds with.
     */
    private static void bargains(StoryWorld w, Director.Config cfg, List<Lead> out) {
        for (House h : w.s.houses()) {
            if (!cfg.bargainers().contains(h.culture())) continue;
            Optional<Person> patron = w.ruler(h.id());
            Optional<Artifact> relic = w.s.artifacts().stream()
                    .filter(a -> a.holder().filter(h.id()::equals).isPresent() && !a.life().isEmpty()).findFirst();
            Optional<HouseId> enemy = w.s.wars().stream().filter(x -> x.involves(h.id()))
                    .map(x -> x.attacker().equals(h.id()) ? x.defender() : x.attacker())
                    .filter(o -> w.ruler(o).isPresent()).findFirst()
                    .or(() -> w.wrongs().stream()
                            .filter(g -> g.holder().equals(h.id()) && !g.against().equals(h.id()))
                            .filter(g -> w.ruler(g.against()).isPresent())
                            .max(Comparator.comparingInt(Grudge::sinceTurn).thenComparing(Grudge::id))
                            .map(Grudge::against))
                    .or(() -> w.s.houses().stream()
                            .filter(o -> o.living() && w.ruler(o.id()).isPresent() && w.realm(o.id()).isPresent())
                            .filter(o -> w.ix.culture(o.culture()).hostileTo(w.ix.culture(h.culture())))
                            .max(Comparator.comparingLong((House o) -> w.ix.power(w.realm(o.id()).orElseThrow()))
                                    .thenComparing(House::id, Comparator.reverseOrder()))
                            .map(House::id));
            if (patron.isEmpty() || enemy.isEmpty()) continue;
            Casting k = new Casting().put(PATRON, ref(patron.get())).put(PRIZE, relic.map(a -> Ref.of(a.id())))
                    .put(TARGET, ref(w.ruler(enemy.get()).orElseThrow())).put(PLACE, w.at(enemy.get()))
                    .put(HOME, seatTown(w, h.id()));
            if (!k.has(PLACE) || (!k.has(PRIZE) && (!k.has(HOME) || w.at(h.id()).isEmpty()))) continue;
            Hook hook = relic.map(a -> Hooks.hook(Hook.Kind.OFFER, a.life().get(a.life().size() - 1)))
                    .orElse(new Hook(Hook.Kind.OFFER, -1, w.turn()));
            out.add(new Lead(hook, Archetype.BARGAIN, "offer:" + h.id().v(), k.list(),
                    List.of(ArcShape.BETRAYAL, ArcShape.VENGEANCE), 30 + w.recency(w.turn())));
        }
    }
}
