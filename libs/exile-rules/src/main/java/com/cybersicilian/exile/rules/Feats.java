package com.cybersicilian.exile.rules;

/**
 * Feats (Skills and perks tab, third draft): every tenth character level gives one. A feat is a verb that belongs to
 * no one skill (Second Wind, Night Eyes, Packrat...), picked from a list of about twenty; ten over a whole game.
 * Feats are permanent: no constellation reset or Legendary refunds them. The list itself is data (Exile Core's feats
 * table); these are the rules over it.
 */
public final class Feats {
    /** One feat per this many character levels. */
    public static final int LEVELS_PER_FEAT = 10;

    private Feats() {}

    /** One feat of the list. {@code id} is the snake_case of its name, e.g. "second_wind". */
    public record Feat(String id, String name, String text) {}

    public enum TakeResult { OK, UNKNOWN, NONE_FREE, ALREADY_TAKEN }

    /** Feats earned by a character level: one at 10, 20, 30... with no last one (the level has no cap). */
    public static int earned(int characterLevel) { return Math.max(0, characterLevel) / LEVELS_PER_FEAT; }
}
