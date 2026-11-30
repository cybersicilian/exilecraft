package com.cybersicilian.exile.rules;

/**
 * Feats (Skills and perks tab, third draft): verbs that belong to no one skill (Second Wind, Night Eyes, Packrat...),
 * about twenty of them, dealt in the level-up {@link Draft} beside the perks. Every tenth character level opens room
 * for one more, so a whole game still holds about ten. Feats are permanent: no constellation reset or Legendary
 * refunds them. The list itself is data (Exile Core's feats table); these are the rules over it.
 */
public final class Feats {
    /** One more feat may be dealt per this many character levels. */
    public static final int LEVELS_PER_FEAT = 10;

    private Feats() {}

    /** One feat of the list. {@code id} is the snake_case of its name, e.g. "second_wind". */
    public record Feat(String id, String name, String text) {}

    /** Feats room has opened for by a character level: one at 10, 20, 30... with no last one (the level has no cap). */
    public static int earned(int characterLevel) { return Math.max(0, characterLevel) / LEVELS_PER_FEAT; }

    /** Whether a draft may deal feats: the character has room for more than it has taken. */
    public static boolean open(int characterLevel, int taken) { return taken < earned(characterLevel); }
}
