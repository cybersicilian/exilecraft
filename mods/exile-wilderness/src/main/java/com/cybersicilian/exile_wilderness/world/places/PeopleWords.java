package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile.rules.names.Peoples;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_wilderness.geo.WordSource;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * The land's words from Exile Core's name engine, by the culture of the voice's id: a stem is the culture's "land"
 * part, a place its "place" part (docs/naming.md). A voice whose culture lacks the part keeps its own tables.
 * {@link PeopleNames} answers from Core's jar before any reload, so worldgen threads can draw from it.
 */
public final class PeopleWords {
    /** Recipe in voices.json to part in Core's cultures. */
    private static final Map<String, String> PARTS = Map.of("stem", "land", "place", "place");
    public static final WordSource SOURCE = (voice, recipe, h) -> word(PeopleNames.peoples(), voice, recipe, h);

    private PeopleWords() {
    }

    /** The word the hash names: the same hash and the same naming data always give the same word. */
    static String word(Peoples peoples, String voice, String recipe, long h) {
        String part = PARTS.get(recipe);
        return part == null || peoples.culture(voice).filter(c -> c.has(part)).isEmpty() ? ""
                : peoples.word(voice, part, new SplittableRandom(h));
    }
}
