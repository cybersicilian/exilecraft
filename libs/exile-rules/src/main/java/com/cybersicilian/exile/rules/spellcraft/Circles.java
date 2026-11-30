package com.cybersicilian.exile.rules.spellcraft;

/**
 * Circles, 1 to 9: how big a spell is, D&D's spell levels worked out from what's in it (docs/progression/spellcraft.md,
 * Circles). The act gates which words exist; Channeling gates the circle you can cast and Arcana the circle you can
 * write.
 */
public final class Circles {
    private Circles() {}

    public static final int MAX = 9;

    /** A sentence: its highest glyph tier doubled, minus one (I 1, II 3, III 5), plus one per two inflections. */
    public static int ofSentence(int highestTier, int inflections) {
        return clamp(2 * highestTier - 1 + inflections / 2);
    }

    /**
     * A named spell: from its Iron's rarity at the level written, common 1 and 2, uncommon 3 and 4, rare 5 and 6,
     * epic 7 and 8, legendary 9.
     */
    public static int ofNamed(int rarity, boolean upperHalf) {
        return clamp(2 * rarity + 1 + (upperHalf ? 1 : 0));
    }

    /**
     * Whether a spell level sits in the upper half of its rarity's levels, {@code lowest} to {@code highest}: the
     * second of two levels, the last two of four. A rarity with one level has no upper half.
     */
    public static boolean upperHalf(int level, int lowest, int highest) {
        if (highest <= lowest) return false;
        return level - lowest >= (highest - lowest + 1) / 2;
    }

    /** One cast: its biggest payload's circle, plus one for each circle-raising deck card that shaped it. */
    public static int ofShot(Shot shot) {
        int top = shot.payloads().stream().mapToInt(Card.Payload::circle).max().orElse(1);
        return clamp(top + shot.raisers());
    }

    /** The highest circle a skill level reaches: circle n at level 12n - 11 (1, 13, 25, ... 97). */
    public static int capAt(int skillLevel) {
        return clamp((Math.max(skillLevel, 1) + 11) / 12);
    }

    /** What happens when someone with this cap casts a spell of this circle. */
    public static Reach reach(int circle, int cap) {
        if (circle <= cap) return Reach.WITHIN;
        return circle == cap + 1 ? Reach.OVERREACH : Reach.BEYOND;
    }

    /** Within your cap; one above it (allowed, and it may surge); or out of reach (refused). */
    public enum Reach { WITHIN, OVERREACH, BEYOND }

    static int clamp(int c) {
        return Math.max(1, Math.min(MAX, c));
    }
}
