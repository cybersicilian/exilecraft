package com.cybersicilian.exile.rules.names;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A word built sound by sound ("phonetic"): each syllable an optional onset, a nucleus and an optional coda, from a
 * people's own inventory, so a Hollowed name is all hard stops and a Starwatch one long open vowels. A syllable after
 * an open one always takes an onset, so vowels never pile up. {@code endings}, when given, close the last syllable
 * instead of a nucleus and coda (a woman's -a or -wen, a man's -us).
 */
public record Phonetic(Weighted<String> onsets, Weighted<String> nuclei, Weighted<String> codas,
                       Weighted<String> endings, Weighted<Integer> syllables,
                       double onsetChance, double codaChance, double finalCodaChance) implements NameGen {
    @Override
    public String draw(Draw d) {
        var r = d.rng();
        return Spelling.capitalise(word(r, syllables.isEmpty() ? 2 : syllables.pick(r)));
    }

    /** A word of {@code n} syllables in these sounds, in small letters (a tongue's words, a name before its capital). */
    public String word(RandomGenerator r, int n) {
        StringBuilder out = new StringBuilder();
        boolean open = false;
        for (int i = 0; i < Math.max(1, n); i++) {
            boolean last = i >= n - 1;
            boolean onset = i == 0 ? r.nextDouble() < onsetChance : open || r.nextDouble() < onsetChance;
            if (onset && !onsets.isEmpty()) out.append(onsets.pick(r));
            if (last && !endings.isEmpty()) {
                out.append(endings.pick(r));
                break;
            }
            out.append(nuclei.pick(r));
            open = true;
            if (!codas.isEmpty() && r.nextDouble() < (last ? finalCodaChance : codaChance)) {
                out.append(codas.pick(r));
                open = false;
            }
        }
        return Spelling.collapse(out.toString());
    }

    /** The same sounds without the name endings: what a people's whole speech is made of. */
    public Phonetic speech() {
        return endings.isEmpty() ? this
                : new Phonetic(onsets, nuclei, codas, Weighted.uniform(List.of()), syllables, onsetChance, codaChance, finalCodaChance);
    }
}
