package com.cybersicilian.exile_wilderness.geo;

/**
 * Where a voice's words come from before its own tables: the game gives Exile Core's name engine (world/places/
 * PeopleWords), so the land is named by the same mixed generators as its people (docs/naming.md); tests and tools
 * without Core give none, and the tables in voices.json answer. A pure function of the hash. No Minecraft types.
 */
@FunctionalInterface
public interface WordSource {
    /** Nothing: every word comes from the voice's tables. */
    WordSource NONE = (voice, recipe, h) -> "";

    /** A word of the voice's recipe ("stem", "place") for the hash, or empty to fall back to the tables. */
    String word(String voice, String recipe, long h);
}
