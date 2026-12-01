package com.cybersicilian.exile.rules.names;

import java.util.List;

/**
 * One way of making a word. A culture's part ({@code given_female}, {@code family}, {@code place}) is usually a
 * {@link Mix} of several, so one people's names come from curated lists, syllables, phonemes, a Markov chain trained on
 * its own names, and words derived from its other parts, all at once. Every generator is a pure function of the
 * draw's random source.
 */
public sealed interface NameGen permits NameGen.Pick, NameGen.Slots, NameGen.Derive, NameGen.Mix, Phonetic, Markov {
    String draw(Draw d);

    /** A curated word ("list"): the hand-written names a people actually uses. */
    record Pick(Weighted<String> names) implements NameGen {
        @Override
        public String draw(Draw d) {
            return names.pick(d.rng());
        }
    }

    /** One slot of a syllabic word: a part from the list, taken with the chance (1 = always). */
    record Slot(Weighted<String> parts, double chance) {
    }

    /** Syllables or morphemes in slots ("syllabic"): Brack + en + wyn, Cold + water. */
    record Slots(List<Slot> slots) implements NameGen {
        public Slots {
            slots = List.copyOf(slots);
        }

        @Override
        public String draw(Draw d) {
            String out = "";
            for (Slot s : slots) {
                if (s.parts().isEmpty() || (s.chance() < 1 && d.rng().nextDouble() >= s.chance())) continue;
                out = Spelling.glue(out, s.parts().pick(d.rng()));
            }
            return Spelling.capitalise(Spelling.collapse(out));
        }
    }

    /**
     * A word made from another part ("derived"): patronyms ({@code %sson} from {@code given_male}), toponyms
     * ({@code of %s} from {@code place}), diminutives. The source part is drawn in the same culture and sex.
     */
    record Derive(String from, Weighted<String> forms) implements NameGen {
        @Override
        public String draw(Draw d) {
            String word = d.part(from);
            return word.isEmpty() ? "" : Spelling.apply(forms.pick(d.rng()), word);
        }
    }

    /** Several generators, one picked by weight per draw ("mix"). */
    record Mix(Weighted<NameGen> of) implements NameGen {
        @Override
        public String draw(Draw d) {
            return of.pick(d.rng()).draw(d);
        }
    }
}
