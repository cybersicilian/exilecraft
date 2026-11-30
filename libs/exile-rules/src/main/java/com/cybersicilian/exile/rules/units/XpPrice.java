package com.cybersicilian.exile.rules.units;

/**
 * What a screen that charges vanilla XP costs in Resonance (#142; design: What the pack removes, XP costs become
 * Resonance). The pack has no XP, so a bridged screen sees levels lent from the Resonance its player holds and every
 * charge it makes is priced here. One level is {@link #R_PER_LEVEL} R, so the levels a screen names are its price.
 *
 * <p>Screens charge two ways. Vanilla's table and anvil take levels; Apothic Enchanting and Apotheosis take raw points
 * ({@code giveExperiencePoints}), worked out from levels counted up from zero. Points are priced as the levels they make
 * from zero, never from the lent level, so a player holding more Resonance never pays less for the same screen.
 */
public final class XpPrice {
    /** A tuning number (docs/progression/DESIGN-CALLS.md, #142). */
    public static final int R_PER_LEVEL = 1;

    private XpPrice() {}

    /** Levels lent to a player holding {@code r}: what a screen may ask of them. */
    public static int lendLevels(int r) {
        return Math.max(0, r) / R_PER_LEVEL;
    }

    /** R for a charge of whole levels. */
    public static int forLevels(int levels) {
        return Math.max(0, levels) * R_PER_LEVEL;
    }

    /** R for a charge of raw points: the levels they make from zero, rounded up. */
    public static int forPoints(int points) {
        return points <= 0 ? 0 : (int) Math.ceil(levelsFromZero(points) * R_PER_LEVEL - 1e-9);
    }

    /** Vanilla's points from {@code level} to the next (Player.getXpNeededForNextLevel). */
    public static int pointsToNext(int level) {
        if (level >= 30) return 112 + (level - 30) * 9;
        if (level >= 15) return 37 + (level - 15) * 5;
        return 7 + level * 2;
    }

    /** Points from level 0 to {@code level}. */
    public static long pointsForLevel(int level) {
        long total = 0;
        for (int l = 0; l < level; l++) total += pointsToNext(l);
        return total;
    }

    /** The levels, with the fraction of the last, that {@code points} make from level 0. */
    public static double levelsFromZero(long points) {
        int level = 0;
        long left = Math.max(0, points);
        while (left >= pointsToNext(level)) left -= pointsToNext(level++);
        return level + (double) left / pointsToNext(level);
    }
}
