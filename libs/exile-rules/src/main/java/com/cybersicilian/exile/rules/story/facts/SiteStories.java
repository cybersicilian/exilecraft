package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.BeastRaided;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Death;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.Outcome;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.PersonDied;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.SiegeSettled;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.StoryWorld;
import com.cybersicilian.exile.rules.story.facts.StoryFact.LastPage;
import com.cybersicilian.exile.rules.story.facts.StoryFact.MinorFigure;
import com.cybersicilian.exile.rules.story.facts.StoryFact.SiteStory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Site stories (docs/exile-ai.md § Fleshing out the world): who built a place, how it fell and who died there, all from
 * the events the history told at it; a last page for those where someone died by more than age; and a survivor for
 * those sacked or raided, named by their people.
 */
final class SiteStories {
    /** How many of a place's dead its story names. */
    static final int DEAD = 3;
    /** Kinds whose making alone is a story; a road, bridge or mine needs a fall or a death. */
    private static final Set<Site.Kind> STORIED = EnumSet.of(Site.Kind.SEAT, Site.Kind.HAMLET, Site.Kind.TOMB,
            Site.Kind.BATTLEFIELD, Site.Kind.WATCHTOWER, Site.Kind.ORDER_HOUSE, Site.Kind.VAULT, Site.Kind.SHRINE,
            Site.Kind.CAMP, Site.Kind.LAIR);

    private SiteStories() {
    }

    /** The events the history told at each site, oldest first. */
    static Map<Integer, List<RealmEvent>> at(StoryWorld w) {
        Map<Integer, List<RealmEvent>> out = new HashMap<>();
        for (RealmEvent e : w.history()) e.head().site().ifPresent(s -> out.computeIfAbsent(s.v(), k -> new ArrayList<>()).add(e));
        return out;
    }

    static List<SiteStory> of(StoryWorld w) {
        Map<Integer, List<RealmEvent>> at = at(w);
        List<SiteStory> out = new ArrayList<>();
        for (Site s : w.s.sites().stream().sorted(Comparator.comparingInt(x -> x.id().v())).toList()) {
            Optional<Long> built = real(w, s.made().eventId());
            Optional<Long> fell = s.fell().flatMap(f -> real(w, f.by().eventId()));
            List<PersonDied> died = at.getOrDefault(s.id().v(), List.of()).stream()
                    .filter(e -> e instanceof PersonDied d && w.resolves(Ref.of(d.person()))).map(PersonDied.class::cast).toList();
            List<PersonDied> named = died.stream().sorted(Comparator.comparing((PersonDied d) -> d.death() == Death.AGE)
                    .thenComparing(Comparator.comparingInt(PersonDied::turn).reversed())).limit(DEAD).toList();
            if (fell.isEmpty() && named.isEmpty() && (built.isEmpty() || !STORIED.contains(s.kind()))) continue;
            Ref.SiteRef ref = Ref.of(s.id());
            Optional<Ref> house = s.house().<Ref>map(Ref::of).filter(w::resolves);
            List<StoryFact.Death> dead = named.stream().map(d -> new StoryFact.Death(Ref.of(d.person()), d.id())).toList();
            Optional<LastPage> page = page(s, died, house, w);
            int builtTurn = built.flatMap(w::event).map(RealmEvent::turn).orElse(0);
            int fellTurn = fell.flatMap(w::event).map(RealmEvent::turn).orElse(0);
            out.add(new SiteStory("site:" + s.id().v(), ref, built, fell, dead, page,
                    FactText.site(ref, house, built.map(b -> builtTurn), s.fell().map(Site.Fall::how).filter(h -> fell.isPresent()),
                            fellTurn, dead)));
        }
        return out;
    }

    /** The last page of the latest to die there by more than age, the fall's dead first. */
    private static Optional<LastPage> page(Site s, List<PersonDied> died, Optional<Ref> house, StoryWorld w) {
        int fellAt = s.fell().flatMap(f -> real(w, f.by().eventId())).flatMap(w::event).map(RealmEvent::turn).orElse(-1);
        return died.stream().filter(d -> d.death() != Death.AGE)
                .max(Comparator.comparing((PersonDied d) -> d.turn() == fellAt).thenComparingInt(PersonDied::turn))
                .map(d -> new LastPage(Ref.of(d.person()), d.id(), FactText.page(d.death(),
                        d.turn() == fellAt ? s.fell().map(Site.Fall::how) : Optional.empty(), house, Ref.of(d.person()), d.turn())));
    }

    /** A survivor of the last sack or raid at each storied place, named by the people whose name for it is current. */
    static List<MinorFigure> survivors(StoryWorld w, List<SiteStory> sites, long seed, Fleshing.Namer namer, Set<String> named) {
        Map<Integer, List<RealmEvent>> at = at(w);
        List<MinorFigure> out = new ArrayList<>();
        for (SiteStory story : sites) {
            Site s = w.site(story.subject().id()).orElseThrow();
            Optional<RealmEvent> blow = at.getOrDefault(s.id().v(), List.of()).stream()
                    .filter(e -> e instanceof SiegeSettled x && (x.outcome() == Outcome.SACKED || x.outcome() == Outcome.RAZED)
                            || e instanceof BeastRaided b && b.dead() > 0)
                    .reduce((a, b) -> b);
            if (blow.isEmpty()) continue;
            RealmEvent e = blow.get();
            Sex sex = Dice.roll(seed, e.turn(), 9313, e.id(), 2) < 0.5 ? Sex.FEMALE : Sex.MALE;
            String name = Fleshing.unique(namer, s.namer(), sex, Dice.hash(seed, (int) e.id(), 9314, 0), named);
            out.add(new MinorFigure("survivor:" + e.id(), MinorFigure.Kind.SURVIVOR, name, s.namer(), sex, story.subject(),
                    e.id(), FactText.survivor(name, story.subject(), e instanceof BeastRaided, e.turn())));
        }
        return out;
    }

    private static Optional<Long> real(StoryWorld w, long id) {
        return id >= 0 && w.event(id).isPresent() ? Optional.of(id) : Optional.empty();
    }
}
