package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.realm.event.Cause;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ArtifactMade;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.ArtifactMoved;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.StoryFact.ArtifactEpithet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The heirlooms' epithets (docs/realms.md R9: "Jev may polish a name or epithet"), by the fleshing's path: each deed of
 * an heirloom's life the history told is an option, the most telling first as R9's naming orders them, and the pick says
 * which one the world names it for. The words are still R9's ({@code Heirlooms}), spelled when read.
 */
final class Epithets {
    /** R9's order, most telling first ({@code ArtifactNames.TELLING}). */
    private static final List<Deed> TELLING = List.of(Deed.LOST, Deed.STOLEN, Deed.PLUNDERED, Deed.WAR, Deed.WED,
            Deed.RECOVERED, Deed.TREASURED);

    private Epithets() {
    }

    /** A deed of an heirloom's life, with the event and whom and where it names. */
    record Option(Deed deed, RealmEvent event, Optional<Ref> who, Optional<Ref> where) {
    }

    static List<ArtifactEpithet> of(StoryWorld w, Picks picks) {
        List<ArtifactEpithet> out = new ArrayList<>();
        for (Artifact a : w.s.artifacts().stream().sorted(Comparator.comparingInt(x -> x.id().v())).toList()) {
            List<Option> l = options(a, w);
            if (l.isEmpty()) continue;
            List<String> labels = new ArrayList<>();
            Map<String, Object> sheet = new LinkedHashMap<>();
            for (Option o : l) {
                String label = o.deed().name() + " in year " + o.event().turn() / StoryWorld.TURNS_A_YEAR;
                while (labels.contains(label)) label += "'";
                labels.add(label);
            }
            sheet.put("form", a.form().name());
            sheet.put("life", labels);
            String id = "artifact:" + a.id().v();
            String got = picks.pick("story_artifact_epithet", id, sheet, Map.of("deed", new Picks.Field(labels, 1))).get("deed");
            Option o = l.get(Math.max(0, labels.indexOf(got)));
            Ref.ArtifactRef ref = Ref.of(a.id());
            out.add(new ArtifactEpithet(id, ref, o.deed(), o.event().id(), o.who(), o.where(),
                    FactText.epithet(ref, o.deed(), o.event().turn(), o.who(), o.where())));
        }
        return out;
    }

    /** Whether R9's epithet for a deed names a place ({@code Lost at}, {@code Taken at}, {@code of}) or a house. */
    private static boolean needsWhere(Deed d) {
        return d == Deed.LOST || d == Deed.PLUNDERED || d == Deed.WAR;
    }

    /** Every deed of its life the history told that R9 can name it for, most telling first, the latest of a kind first. */
    static List<Option> options(Artifact a, StoryWorld w) {
        List<Option> out = new ArrayList<>();
        List<HouseId> had = new ArrayList<>();
        for (Cause c : a.life()) {
            Optional<RealmEvent> e = c.eventId() < 0 ? Optional.empty() : w.event(c.eventId());
            if (e.isEmpty()) continue;
            Optional<Ref> land = Optional.<Ref>of(Ref.of(e.get().where())).filter(w::resolves);
            switch (e.get()) {
                case ArtifactMade m -> {
                    Optional<Ref> house = m.artifact().holder().<Ref>map(Ref::of).filter(w::resolves);
                    Deed d = switch (m.occasion()) {
                        case WEDDING -> Deed.WED;
                        case VICTORY -> Deed.WAR;
                        case CORONATION, FOUNDING -> Deed.TREASURED;
                    };
                    out.add(new Option(d, m, house, land));
                    m.artifact().holder().ifPresent(had::add);
                }
                case ArtifactMoved m -> {
                    Optional<Ref> to = m.to().<Ref>map(Ref::of).filter(w::resolves);
                    Optional<Ref> lost = m.lostAt().<Ref>map(Ref::of).filter(w::resolves).or(() -> land);
                    Deed d = switch (m.how()) {
                        case PLUNDERED -> Deed.PLUNDERED;
                        case STOLEN -> Deed.STOLEN;
                        case SURRENDERED -> Deed.WAR;
                        case MISHAP, EXTINCTION -> Deed.LOST;
                    };
                    if (m.to().isPresent() && had.contains(m.to().get()) && d != Deed.LOST) d = Deed.RECOVERED;
                    out.add(new Option(d, m, to, d == Deed.LOST ? lost : land));
                    m.to().ifPresent(had::add);
                }
                default -> { }
            }
        }
        out.removeIf(o -> needsWhere(o.deed()) ? o.where().isEmpty() : o.deed() != Deed.RECOVERED && o.who().isEmpty());
        out.sort(Comparator.comparingInt((Option o) -> TELLING.indexOf(o.deed()))
                .thenComparing(Comparator.comparingLong((Option o) -> o.event().id()).reversed()));
        return out;
    }
}
