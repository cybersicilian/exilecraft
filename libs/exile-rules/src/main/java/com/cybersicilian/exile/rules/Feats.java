package com.cybersicilian.exile.rules;

import java.util.Collection;
import java.util.Set;

/**
 * Feats (Skills and perks tab, third draft): verbs that belong to no one skill (Last Stand, Night Eyes, Packrat...),
 * dealt in the level-up {@link Draft} beside the perks. The first opens at character level {@link #FIRST_LEVEL}, then
 * every tenth level opens room for one more. Feats are permanent: no constellation reset or Legendary refunds them.
 * The list itself is data (Exile Core's feats table); these are the rules over it.
 *
 * <p>Knacks (Ian, 2026-12-04: "more level up options at lower levels too until players can start choosing perks") are
 * small feats marked {@code "knack": true}. They fill the perk and feat slots of an offer that has too few perks and
 * feats to fill them, which is every offer until a skill reaches its first perks, and they never use the feat
 * allowance or serve as creation boons.
 */
public final class Feats {
    /** The character level the first feat opens at. */
    public static final int FIRST_LEVEL = 2;
    /** One more feat may be dealt per this many character levels. */
    public static final int LEVELS_PER_FEAT = 10;

    private Feats() {}

    /** One feat of the list. {@code id} is the snake_case of its name, e.g. "last_stand"; a knack is a small one. */
    public record Feat(String id, String name, String text, boolean knack) {
        public Feat(String id, String name, String text) { this(id, name, text, false); }
    }

    /** Feats room has opened for by a character level: one at 2, then one more at 10, 20, 30... (the level caps at 999). */
    public static int earned(int characterLevel) {
        return characterLevel < FIRST_LEVEL ? 0 : 1 + characterLevel / LEVELS_PER_FEAT;
    }

    /** Whether a draft may deal feats: the character has room for more than it has taken. */
    public static boolean open(int characterLevel, int taken) { return taken < earned(characterLevel); }

    /** How many of the feats taken count against the allowance: every one but the knacks. */
    public static int counted(Collection<String> taken, Set<String> knacks) {
        int n = 0;
        for (String id : taken) if (!knacks.contains(id)) n++;
        return n;
    }
}
