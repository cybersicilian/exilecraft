package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.BeastWoke;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Drifted;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Beast;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.ActBand;
import com.cybersicilian.exile.rules.story.Director;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Decay;
import com.cybersicilian.exile.rules.story.delve.Delve.Passage;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;
import com.cybersicilian.exile.rules.story.delve.Delve.Shell;
import com.cybersicilian.exile.rules.story.delve.Delve.Wound;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Plans the {@link Delve} of each site the history left worth going into (docs/emergent-dungeons.md): a fallen seat
 * or hamlet, a battlefield, a crypt, a tower, a vault, a shrine, a camp, a lair. Standing towns, mines, order houses,
 * roads and bridges are lived in or walked on, not delved.
 *
 * <p>The rooms follow the place's story, outward to inward: the threshold with the mark of its fall; the room where
 * its story is told; the burial rooms of those who died there (a crypt's go down one below another, the rest branch
 * off the story room); then, behind the dead, the hoard where heirlooms were lost; and deepest, the den of the beast
 * that holds it. Pure and seeded only by the ledger: no dice, so one history gives one delve.
 */
public final class Delves {
    /** How many of a place's events its telling names, loudest first. */
    public static final int TOLD = 6;
    /** How many graves lie in one burial room, and how many burial rooms a delve has at most. */
    public static final int GRAVES_A_ROOM = 3, BURIAL_ROOMS = 3;
    /** How many deaths of one cause at a place leave their own scar (a plague pit, silt to the sills). */
    public static final int SCARRING = 3;

    private Delves() {
    }

    /** The delve of every site that makes one, by site id. */
    public static List<Delve> plan(StoryWorld w, Director.Config cfg) {
        Map<Integer, List<RealmEvent>> at = eventsAt(w);
        return w.s.sites().stream().sorted(Comparator.comparingInt(s -> s.id().v()))
                .flatMap(s -> plan(w, s, cfg, at.getOrDefault(s.id().v(), List.of())).stream()).toList();
    }

    /**
     * The delves of the sites named ({@code sites}, by id) that make one, by site id (#2328): what the live turn asks
     * for the places a season touched, reading the history once for all of them.
     */
    public static List<Delve> plan(StoryWorld w, Director.Config cfg, java.util.Collection<Integer> sites) {
        if (sites.isEmpty()) return List.of();
        Map<Integer, List<RealmEvent>> at = eventsAt(w);
        return w.s.sites().stream().filter(s -> sites.contains(s.id().v())).sorted(Comparator.comparingInt(s -> s.id().v()))
                .flatMap(s -> plan(w, s, cfg, at.getOrDefault(s.id().v(), List.of())).stream()).toList();
    }

    /** The delve of one site, if it makes one. */
    public static Optional<Delve> plan(StoryWorld w, Site s, Director.Config cfg) {
        return plan(w, s, cfg, eventsAt(w).getOrDefault(s.id().v(), List.of()));
    }

    /** What a site is as a delve; empty for the places that are lived in or walked on. */
    public static Optional<Shell> shell(Site s) {
        return Optional.ofNullable(switch (s.kind()) {
            case SEAT -> s.standing() ? null : Shell.KEEP;
            case HAMLET -> s.standing() ? null : Shell.VILLAGE;
            case BATTLEFIELD -> Shell.BARROW;
            case TOMB -> Shell.CRYPT;
            case WATCHTOWER -> Shell.TOWER;
            case LAIR -> Shell.DEN;
            case VAULT -> Shell.VAULT;
            case SHRINE -> Shell.SHRINE;
            case CAMP -> Shell.CAMP;
            case MINE, ORDER_HOUSE, ROAD, BRIDGE -> null;
        });
    }

    /** The events the history told at each site, oldest first. */
    public static Map<Integer, List<RealmEvent>> eventsAt(StoryWorld w) {
        Map<Integer, List<RealmEvent>> out = new HashMap<>();
        for (RealmEvent e : w.history()) {
            e.head().site().ifPresent(s -> out.computeIfAbsent(s.v(), k -> new ArrayList<>()).add(e));
        }
        return out;
    }

    private static Optional<Delve> plan(StoryWorld w, Site s, Director.Config cfg, List<RealmEvent> here) {
        Optional<Shell> shell = shell(s);
        if (shell.isEmpty()) return Optional.empty();
        Ref.SiteRef ref = Ref.of(s.id());
        Optional<Beast> beast = w.s.beasts().stream().filter(b -> b.lair().equals(s.id())).findFirst();

        List<Content> scars = scars(w, s, here);
        List<Long> told = here.stream().filter(e -> !(e instanceof Drifted))
                .sorted(Comparator.comparingInt((RealmEvent e) -> e.head().salience()).reversed()
                        .thenComparing(Comparator.comparingInt(RealmEvent::turn).reversed())
                        .thenComparingLong(e -> e.head().id()))
                .limit(TOLD).map(e -> e.head().id()).toList();
        List<PersonDied> dead = here.stream().filter(e -> e instanceof PersonDied d && w.resolves(Ref.of(d.person())))
                .map(PersonDied.class::cast)
                .sorted(Comparator.comparing((PersonDied d) -> d.death() == Death.AGE)
                        .thenComparing(Comparator.comparingInt(PersonDied::turn).reversed())
                        .thenComparingLong(d -> d.head().id()))
                .toList();
        boolean den = beast.isPresent();
        List<Content> heroes = den ? dead.stream().filter(d -> d.death() == Death.BEAST).map(Delves::grave).toList()
                : List.of();
        List<Content> graves = dead.stream().filter(d -> !den || d.death() != Death.BEAST).limit(
                (long) GRAVES_A_ROOM * BURIAL_ROOMS).map(Delves::grave).toList();
        List<Content> lost = w.s.artifacts().stream().filter(a -> a.lostIn().equals(Optional.of(s.id())))
                .sorted(Comparator.comparingInt(a -> a.id().v()))
                .flatMap(a -> lostBy(w, a).map(e -> (Content) new Content.Lost(Ref.of(a.id()), e)).stream()).toList();
        Optional<Content> lair = beast.flatMap(b -> lairEvent(w, b, here).map(e -> new Content.Lair(Ref.of(b.id()), b.alive(), e)));

        Layout l = new Layout();
        int threshold = l.room(Room.Kind.THRESHOLD, -1, scars, shell.get() == Shell.KEEP ? Room.Size.LARGE : null);
        int story = told.isEmpty() ? threshold : l.room(Room.Kind.STORY, threshold, List.of(new Content.Telling(told)), null);
        int inner = story;
        for (int i = 0; i < graves.size(); i += GRAVES_A_ROOM) {
            List<Content> lie = graves.subList(i, Math.min(graves.size(), i + GRAVES_A_ROOM));
            int from = shell.get() == Shell.CRYPT ? inner : story;
            int r = l.room(Room.Kind.BURIAL, from, lie, null);
            if (l.depth(r) > l.depth(inner)) inner = r;
        }
        if (!lost.isEmpty()) inner = l.room(Room.Kind.HOARD, inner, lost, null);
        if (lair.isPresent()) {
            List<Content> in = new ArrayList<>();
            in.add(lair.get());
            in.addAll(heroes);
            l.room(Room.Kind.DEN, inner, in, shell.get() == Shell.DEN ? Room.Size.LARGE : null);
        }

        int since = s.fell().map(f -> f.by().turn()).orElse(s.made().turn());
        int years = Math.max(0, (w.turn() - since) / StoryWorld.TURNS_A_YEAR);
        ActBand band = w.land(s.land()).map(x -> cfg.band(x.ring())).orElse(cfg.band(0));
        return Optional.of(new Delve(ref, s.kind(), shell.get(), s.builder(), Decay.of(years), years, band, l.rooms,
                l.passages));
    }

    private static Content grave(PersonDied d) {
        return new Content.Grave(Ref.of(d.person()), d.death(), d.head().id());
    }

    /** How the place fell, and the plague, flood or Starfall that took enough of its people to leave a mark. */
    private static List<Content> scars(StoryWorld w, Site s, List<RealmEvent> here) {
        List<Content> out = new ArrayList<>();
        s.fell().filter(f -> w.event(f.by().eventId()).isPresent()).ifPresent(f -> out.add(new Content.Scar(
                switch (f.how()) {
                    case RAZED -> Wound.BURNT;
                    case RAVAGED -> Wound.RAVAGED;
                    case ABANDONED -> Wound.ABANDONED;
                    case CLEARED -> Wound.CLEARED;
                }, f.by().eventId())));
        for (Death cause : List.of(Death.PLAGUE, Death.FLOOD, Death.STARFALL)) {
            List<PersonDied> of = here.stream().filter(e -> e instanceof PersonDied d && d.death() == cause)
                    .map(PersonDied.class::cast).toList();
            if (of.size() < SCARRING) continue;
            Wound wound = cause == Death.PLAGUE ? Wound.PLAGUE : cause == Death.FLOOD ? Wound.FLOOD : Wound.STARFALL;
            out.add(new Content.Scar(wound, of.get(of.size() - 1).head().id()));
        }
        return out;
    }

    /** The event that left an heirloom here: the last in its life the history told. */
    private static Optional<Long> lostBy(StoryWorld w, Artifact a) {
        for (int i = a.life().size() - 1; i >= 0; i--) {
            long id = a.life().get(i).eventId();
            if (w.event(id).isPresent()) return Optional.of(id);
        }
        return Optional.empty();
    }

    /** The beast's slaying when it is dead, else its waking. */
    private static Optional<Long> lairEvent(StoryWorld w, Beast b, List<RealmEvent> here) {
        if (b.slain().isPresent()) {
            long id = b.slain().get().cause().eventId();
            return w.event(id).isPresent() ? Optional.of(id) : Optional.empty();
        }
        return w.history().stream().filter(e -> e instanceof BeastWoke x && x.beast().id().equals(b.id()))
                .map(e -> e.head().id()).findFirst()
                .or(() -> here.stream().map(e -> e.head().id()).findFirst());
    }

    /** Rooms as they are added: each hangs off one room outward of it, one deeper. */
    private static final class Layout {
        final List<Room> rooms = new ArrayList<>();
        final List<Passage> passages = new ArrayList<>();

        int room(Room.Kind kind, int from, List<Content> contents, Room.Size size) {
            int id = rooms.size();
            int depth = from < 0 ? 0 : depth(from) + 1;
            rooms.add(new Room(id, kind, depth, size != null ? size : size(contents.size()), contents));
            if (from >= 0) passages.add(new Passage(from, id));
            return id;
        }

        int depth(int room) {
            return rooms.get(room).depth();
        }

        static Room.Size size(int things) {
            return things <= 1 ? Room.Size.SMALL : things <= 3 ? Room.Size.MEDIUM : Room.Size.LARGE;
        }
    }
}
