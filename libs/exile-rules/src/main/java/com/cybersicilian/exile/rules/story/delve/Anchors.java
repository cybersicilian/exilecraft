package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.realm.model.Ids.SiteId;
import com.cybersicilian.exile.rules.story.Objective;
import com.cybersicilian.exile.rules.story.Questline;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.Undertaking;
import com.cybersicilian.exile.rules.story.Verb;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Where in a delve each of a questline's objectives is met (docs/emergent-dungeons.md § Anchors): reaching the site is
 * crossing its threshold, reading it is the story room's stone, recovering or lifting an heirloom lost there is its
 * hoard, and slaying or finding the beast that lairs there is its den. The game tests an objective by the room's bounds
 * once the delve is built, and the atlas pins the room, not just the land.
 */
public final class Anchors {
    private Anchors() {
    }

    /** One objective, met in one room. */
    public record Anchor(Objective objective, int room) {
    }

    /** The anchors of every objective of the questline that happens in this delve. */
    public static List<Anchor> of(Delve d, Questline q, StoryWorld w) {
        List<Anchor> out = new ArrayList<>();
        for (Objective o : objectives(q)) {
            if (belongs(o, d, w)) room(o, d).ifPresent(r -> out.add(new Anchor(o, r.id())));
        }
        return out;
    }

    /** The objectives that happen in this delve and have no room in it: a questline the delve cannot hold. */
    public static List<Objective> missed(Delve d, Questline q, StoryWorld w) {
        return objectives(q).stream().filter(o -> belongs(o, d, w) && room(o, d).isEmpty()).toList();
    }

    /** Every objective of a questline: its undertakings' stages, then its endings. */
    public static List<Objective> objectives(Questline q) {
        List<Objective> all = new ArrayList<>();
        for (Undertaking u : q.undertakings()) u.stages().forEach(s -> all.addAll(s.objectives()));
        q.endings().forEach(e -> all.addAll(e.objectives()));
        return all;
    }

    /** Whether an objective happens in the delve: at its site, on an heirloom lost there, or on its beast. */
    public static boolean belongs(Objective o, Delve d, StoryWorld w) {
        SiteId site = d.site().id();
        return switch (o.target()) {
            case Ref.SiteRef s -> s.equals(d.site());
            case Ref.ArtifactRef a -> w.artifact(a.id()).flatMap(x -> x.lostIn()).filter(site::equals).isPresent();
            case Ref.BeastRef b -> w.beast(b.id()).filter(x -> x.lair().equals(site)).isPresent();
            default -> false;
        };
    }

    private static Optional<Room> room(Objective o, Delve d) {
        Verb v = o.verb();
        return switch (o.target()) {
            case Ref.SiteRef s -> v == Verb.READ
                    ? d.rooms(Room.Kind.STORY).stream().findFirst()
                    : d.rooms(Room.Kind.THRESHOLD).stream().findFirst();
            case Ref.ArtifactRef a -> find(d, c -> c instanceof Content.Lost l && l.artifact().equals(a));
            case Ref.BeastRef b -> find(d, c -> c instanceof Content.Lair l && l.beast().equals(b) && l.alive());
            default -> Optional.empty();
        };
    }

    private static Optional<Room> find(Delve d, java.util.function.Predicate<Content> p) {
        return d.contents().stream().filter(p).findFirst().flatMap(d::holding);
    }
}
