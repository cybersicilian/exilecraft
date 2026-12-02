package com.cybersicilian.exile.rules.character;

import java.util.List;
import java.util.Map;

/**
 * A playable species, picked once at character creation (docs/characters.md). Every species has one verb and one
 * price, both carried out by its {@link Effects}; {@code culture} is the people its names are drawn from (Exile Core's
 * naming cultures). The list itself is data (Exile Core's {@code exile/characters/species.json}).
 *
 * @param kin    the faction whose race this is (Exile Legends' faction id, e.g. {@code exile_legends:kobolds}), or empty:
 *               its members take the character for one of their own
 * @param regard first impressions, by people: {@link #TOWNSFOLK} for townsfolk, a faction id for that faction's
 *               envoys. What a stranger of that people feels toward the character before anything has happened
 *               between them (−100 to 100, as a townsperson's relationship); a people not listed starts at 0, the
 *               kin faction at {@link #KIN_REGARD}
 * @param recommended the backgrounds that suit it, by id: marked on the creation sheet, never forced
 */
public record Species(String id, String name, String text, String verb, String verbText, String price, String priceText,
                      String culture, Effects effects, String kin, Map<String, Integer> regard, List<String> recommended) {
    /** The people key for a town's own townsfolk in {@link #regard}. */
    public static final String TOWNSFOLK = "townsfolk";
    /** What a faction's envoys feel at first for one of their own kin, unless {@link #regard} says otherwise. */
    public static final int KIN_REGARD = 25;

    public Species {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("a species needs an id");
        if (verb == null || verb.isBlank()) throw new IllegalArgumentException(id + ": a species needs its one verb");
        if (effects == null) effects = Effects.NONE;
        if (kin == null) kin = "";
        regard = regard == null ? Map.of() : Map.copyOf(regard);
        recommended = recommended == null ? List.of() : List.copyOf(recommended);
    }

    /** A species no background suits better than another. */
    public Species(String id, String name, String text, String verb, String verbText, String price, String priceText,
                   String culture, Effects effects, String kin, Map<String, Integer> regard) {
        this(id, name, text, verb, verbText, price, priceText, culture, effects, kin, regard, List.of());
    }

    /** A species with no kin faction and no prejudice either way. */
    public Species(String id, String name, String text, String verb, String verbText, String price, String priceText,
                   String culture, Effects effects) {
        this(id, name, text, verb, verbText, price, priceText, culture, effects, "", Map.of());
    }

    /** Whether this is a faction's race. */
    public boolean hasKin() { return !kin.isEmpty(); }

    /** A stranger's first impression of this species, from the people {@code people} (townsfolk or a faction id). */
    public int regard(String people) {
        Integer r = regard.get(people);
        if (r != null) return r;
        return hasKin() && kin.equals(people) ? KIN_REGARD : 0;
    }
}
