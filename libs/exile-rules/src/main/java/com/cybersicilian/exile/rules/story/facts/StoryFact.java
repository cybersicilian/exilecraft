package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile.rules.realm.model.Ids.CultureId;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.facts.Inner.Fear;
import com.cybersicilian.exile.rules.story.facts.Inner.Habit;
import com.cybersicilian.exile.rules.story.facts.Inner.Secret;
import com.cybersicilian.exile.rules.story.facts.Inner.Voice;
import com.cybersicilian.exile.rules.story.facts.Inner.Want;
import com.cybersicilian.exile.rules.story.facts.Inner.Wound;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * What fleshing out the world adds to the story ledger (docs/exile-ai.md § Fleshing out the world): typed facts, each
 * citing the realm events it rests on and carrying its one written sentence, marked as from the director (a template)
 * or the writer (checked text). The realm rules never read them; talk, rumours and the Chronicle do.
 */
public sealed interface StoryFact {
    /** Stable within a world: the kind and the ledger id it is about. */
    String id();

    /** What the fact is about; a minor figure's is what they lived through. */
    Ref subject();

    /** The events it rests on: never empty, every one in the history. */
    List<Long> cites();

    /** Its one written sentence. */
    Said said();

    /** Who wrote a fact's sentence. */
    enum Source { DIRECTOR, WRITER }

    /** One pick from a closed list, with the event that makes it true and whom it is about. */
    record Pick<E extends Enum<E>>(E value, long event, Optional<Ref> about) {
    }

    /** A figure's inner life (closed fields, each picked against the figure's facts). */
    record InnerLife(String id, Ref.PersonRef subject, Pick<Want> want, Pick<Wound> wound, Pick<Fear> fear,
                     Pick<Secret> secret, Pick<Voice> voice, List<Pick<Habit>> habits, Said said) implements StoryFact {
        public InnerLife {
            habits = List.copyOf(habits);
        }

        @Override
        public List<Long> cites() {
            List<Pick<?>> all = new ArrayList<>(List.of(want, wound, fear, secret, voice));
            all.addAll(habits);
            return sorted(all.stream().map(Pick::event).toList());
        }
    }

    /** Someone who died at a site, and the event that tells it. */
    record Death(Ref.PersonRef who, long event) {
    }

    /** The last page someone wrote at a site before they died there, written from the ledger. */
    record LastPage(Ref.PersonRef writer, long event, Said said) {
    }

    /** A site's story: who built it, how it fell, who died there, and for some a last page. */
    record SiteStory(String id, Ref.SiteRef subject, Optional<Long> built, Optional<Long> fell, List<Death> dead,
                     Optional<LastPage> page, Said said) implements StoryFact {
        public SiteStory {
            dead = List.copyOf(dead);
        }

        @Override
        public List<Long> cites() {
            List<Long> l = new ArrayList<>();
            built.ifPresent(l::add);
            fell.ifPresent(l::add);
            dead.forEach(d -> l.add(d.event()));
            page.ifPresent(p -> l.add(p.event()));
            return sorted(l);
        }
    }

    /**
     * Someone a story needs (a survivor of a sack, the witness to a murder), named by Peoples and tied to one event. They
     * live only in the story ledger; the realm rules see them through deeds alone.
     */
    record MinorFigure(String id, Kind kind, String name, CultureId people, Sex sex, Ref subject, long event, Said said)
            implements StoryFact {
        public enum Kind { SURVIVOR, WITNESS }

        @Override
        public List<Long> cites() { return List.of(event); }
    }

    /** The deed of an heirloom's life its epithet is drawn from (R9's naming, polished by the same path). */
    record ArtifactEpithet(String id, Ref.ArtifactRef subject, Deed deed, long event, Optional<Ref> who,
                           Optional<Ref> where, Said said) implements StoryFact {
        @Override
        public List<Long> cites() { return List.of(event); }
    }

    private static List<Long> sorted(List<Long> ids) {
        return List.copyOf(new TreeSet<>(ids));
    }
}
