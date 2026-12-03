package com.cybersicilian.exile.rules.story.facts;

import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.story.Ref;
import com.cybersicilian.exile.rules.story.facts.StoryFact.Source;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * A written sentence with its names left as slots: {@code "{who} wants {want}."}. The text holds no name, date or number
 * of its own; each {@code {slot}} is filled from the ledger when it is read (docs/exile-ai.md rule 3: the writer gets
 * names, it never makes them). {@link Wording#problems} checks that.
 */
public record Said(String text, Map<String, Slot> slots, Source source) {
    public Said {
        slots = new TreeMap<>(slots);
    }

    /** What a slot is filled with. */
    public sealed interface Slot {
        /** The ledger's name for a ref. */
        record Of(Ref ref) implements Slot {
        }

        /** A season of the history, as the calendar tells it. */
        record When(int turn) implements Slot {
        }

        /** A minor figure's name, as Peoples gave it. */
        record Named(String name) implements Slot {
        }

        /** An heirloom's epithet as R9's naming spells it from one deed of its life. */
        record Epithet(Ref.ArtifactRef artifact, Deed deed, int turn, Optional<Ref> who, Optional<Ref> where)
                implements Slot {
        }
    }

    public Said by(Source s) {
        return new Said(text, slots, s);
    }

    static Said of(String text, Map<String, Slot> slots) {
        return new Said(text, slots, Source.DIRECTOR);
    }
}
