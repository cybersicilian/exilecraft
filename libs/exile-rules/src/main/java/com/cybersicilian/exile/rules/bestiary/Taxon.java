package com.cybersicilian.exile.rules.bestiary;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A creature's scientific name in the Artificer's Bestiary: a binomial ({@code Necrosus vulgaris}) or, for a regional
 * form of a species, a trinomial ({@code Necrosus vulgaris glacialis}). Biome variants of one mob are subspecies of
 * it, so the book can say which creatures are kin. The genus places it in the Systema's tree ({@link Systema}).
 *
 * @param genus      capitalised, letters only
 * @param species    the specific epithet, lower case
 * @param subspecies the subspecific epithet, lower case, or empty
 */
public record Taxon(String genus, String species, String subspecies) {
    private static final Pattern NAME = Pattern.compile("([A-Z][a-z]+) ([a-z]+(?:-[a-z]+)?)(?: ([a-z]+(?:-[a-z]+)?))?");

    /** Reads "Genus species" or "Genus species subspecies"; empty when the text is not one. */
    public static Optional<Taxon> parse(String text) {
        Matcher m = NAME.matcher(text == null ? "" : text.trim());
        if (!m.matches()) return Optional.empty();
        return Optional.of(new Taxon(m.group(1), m.group(2), m.group(3) == null ? "" : m.group(3)));
    }

    /** The genus and species: what two subspecies of one species share. */
    public String binomial() {
        return genus + " " + species;
    }

    @Override
    public String toString() {
        return subspecies.isEmpty() ? binomial() : binomial() + " " + subspecies;
    }
}
