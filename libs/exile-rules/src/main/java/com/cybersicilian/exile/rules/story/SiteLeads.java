package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.BeastRaided;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiteFell;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Beast;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.story.Lead.Casting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.cybersicilian.exile.rules.story.Hooks.ref;
import static com.cybersicilian.exile.rules.story.Hooks.seatTown;
import static com.cybersicilian.exile.rules.story.Role.*;

/**
 * The leads the site ledger gives (#1680, docs/exile-ai.md § Places in the story). A lead whose fact happened at a
 * place the history made is pinned to it ({@link Role#SITE}): the field a parent fell on, the ruin or field an
 * heirloom was lost in, else the tomb of the heirloom's maker, and the shape's reversal goes there. A town razed or
 * ravaged within memory is a board job for the nearest living town, which took its people. A beast that still raids
 * is a bounty for the house it last wronged.
 */
final class SiteLeads {
    /** What a place adds to a lead's weight: the history left something to stand in. */
    static final int PLACE_WEIGHT = 5;

    private SiteLeads() {
    }

    static void find(StoryWorld w, Director.Config cfg, List<Lead> out) {
        pin(w, out);
        ruins(w, cfg, out);
        lairs(w, out);
    }

    /** A site worth going to: not a standing town (where every land's news happens), but a ruin, a field, a tomb. */
    static boolean storied(Site s) {
        return switch (s.kind()) {
            case SEAT, HAMLET -> !s.standing();
            case BATTLEFIELD, TOMB, WATCHTOWER, VAULT, SHRINE, CAMP, LAIR -> true;
            case MINE, ORDER_HOUSE, ROAD, BRIDGE -> false;
        };
    }

    private static void pin(StoryWorld w, List<Lead> out) {
        Map<Integer, Site> tombs = new HashMap<>();
        for (RealmEvent e : w.history()) {
            if (e instanceof PersonDied d) {
                d.head().site().flatMap(w::site).filter(s -> s.kind() == Site.Kind.TOMB)
                        .ifPresent(s -> tombs.put(d.person().v(), s));
            }
        }
        for (int i = 0; i < out.size(); i++) {
            Lead l = out.get(i);
            if (l.has(SITE)) continue;
            Optional<Site> at = w.event(l.hook().event()).flatMap(e -> e.head().site()).flatMap(w::site)
                    .filter(SiteLeads::storied);
            if (at.isEmpty() && l.archetype() == Archetype.RECOVERY) {
                at = l.role(PRIZE).flatMap(p -> w.artifact(((Ref.ArtifactRef) p).id())).map(Artifact::maker)
                        .map(m -> tombs.get(m.v()));
            }
            if (at.isEmpty()) continue;
            List<Cast> cast = new ArrayList<>(l.cast());
            cast.add(new Cast(SITE, Ref.of(at.get().id())));
            out.set(i, new Lead(l.hook(), l.archetype(), l.subject(), cast, l.shapes(), l.weight() + PLACE_WEIGHT));
        }
    }

    /** A town razed or ravaged within memory: its survivors went to the nearest living town, whose lord asks. */
    private static void ruins(StoryWorld w, Director.Config cfg, List<Lead> out) {
        for (Site s : w.s.sites()) {
            if (!s.settlement() || s.fell().isEmpty()) continue;
            Site.Fall f = s.fell().get();
            if ((f.how() != Site.How.RAZED && f.how() != Site.How.RAVAGED) || !w.within(f.by().turn(), cfg.memoryYears())) {
                continue;
            }
            Optional<TownView> town = w.w.towns().stream().filter(t -> lordOf(w, t.land()).isPresent())
                    .min(Comparator.comparingInt((TownView t) -> w.ix.geo.hops(s.land(), t.land()))
                            .thenComparing(TownView::id));
            if (town.isEmpty()) continue;
            Person lord = lordOf(w, town.get().land()).orElseThrow();
            Optional<Person> razer = cause(w, f.by()).filter(e -> e instanceof SiegeSettled)
                    .map(e -> new HouseId((int) (long) e.figures().get(0))).flatMap(w::ruler)
                    .filter(p -> !p.house().equals(lord.house()));
            Casting k = new Casting().put(PATRON, ref(lord)).put(TOWN, Ref.of(town.get().id()))
                    .put(SITE, Ref.of(s.id())).put(PLACE, w.at(s.land()))
                    .put(HOME, seatTown(w, lord.house()).filter(t -> t.v() != town.get().id().v()))
                    .put(LIEGE, w.realm(lord.house()).flatMap(r -> Hooks.liegeOf(w, r)).map(Hooks::ref))
                    .put(TARGET, razer.map(Hooks::ref));
            if (!k.has(PLACE)) continue;
            out.add(new Lead(new Hook(Hook.Kind.TOWN_RUINED, f.by().eventId(), f.by().turn()), Archetype.BOARD,
                    "ruin:" + s.id().v(), k.list(), List.of(ArcShape.RESTORATION),
                    30 + PLACE_WEIGHT + w.recency(f.by().turn())));
        }
    }

    /**
     * A beast that still lives and has raided a house whose ruler lives: the latest such raid's house asks, for the
     * town it fell on (or its own seat when that town is gone); its kin the beast killed are the fallen.
     */
    private static void lairs(StoryWorld w, List<Lead> out) {
        for (Beast b : w.s.beasts()) {
            if (!b.alive()) continue;
            BeastRaided last = null;
            Set<Long> raids = new HashSet<>();
            for (RealmEvent e : w.history()) {
                if (!(e instanceof BeastRaided r) || !r.beast().equals(b.id())) continue;
                raids.add(r.id());
                if (r.wronged().flatMap(w::ruler).isPresent()) last = r;
            }
            if (last == null) continue;
            HouseId h = last.wronged().orElseThrow();
            Person lord = w.ruler(h).orElseThrow();
            Optional<Ref.TownRef> town = w.town(last.town()).map(t -> Ref.of(t.id())).or(() -> seatTown(w, h));
            Optional<Ref.PersonRef> fallen = w.history().stream()
                    .filter(e -> e instanceof PersonDied d && d.death() == RealmEvent.Death.BEAST)
                    .map(e -> (PersonDied) e)
                    .filter(d -> w.houseOf(d.person()).filter(h::equals).isPresent())
                    .filter(d -> d.head().site().filter(b.lair()::equals).isPresent()
                            || d.head().causes().stream().anyMatch(c -> raids.contains(c.eventId())))
                    .reduce((a, x) -> x).map(d -> Ref.of(d.person()));
            Casting k = new Casting().put(PATRON, ref(lord)).put(BEAST, Ref.of(b.id())).put(SITE, Ref.of(b.lair()))
                    .put(PLACE, w.at(b.land())).put(TOWN, town).put(FALLEN, fallen)
                    .put(HOME, seatTown(w, h).filter(t -> town.map(x -> x.v() != t.v()).orElse(true)))
                    .put(LIEGE, w.realm(h).flatMap(r -> Hooks.liegeOf(w, r)).map(Hooks::ref));
            if (!k.has(PLACE) || !k.has(TOWN)) continue;
            out.add(new Lead(new Hook(Hook.Kind.BEAST_RAIDED, last.id(), last.turn()), Archetype.BOUNTY,
                    "beast:" + b.id().v(), k.list(), List.of(ArcShape.VENGEANCE, ArcShape.RESTORATION),
                    40 + PLACE_WEIGHT + w.recency(last.turn())));
        }
    }

    /** The lord of the land a town stands in now. */
    private static Optional<Person> lordOf(StoryWorld w, LandId land) {
        return w.ix.realmHouse(land).flatMap(w::ruler);
    }

    /** What made a site fall: the siege or raid its SiteFell names as its cause. */
    private static Optional<RealmEvent> cause(StoryWorld w, Cause fell) {
        return w.event(fell.eventId(), SiteFell.class).flatMap(e -> e.head().causes().stream().findFirst())
                .flatMap(c -> w.event(c.eventId()));
    }
}
