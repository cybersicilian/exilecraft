package com.cybersicilian.exile.rules;

/**
 * The flat bonus every skill's raw level gives its own work (Skills and perks tab). It is the same for everyone at a
 * level and grows evenly from nothing at level 1 to the table's figure at 99. It is the only number a skill raises:
 * perks add verbs, never a bigger bonus.
 *
 * <p>Gear may add bonus levels on top (Ian, 2026-12-05: "flat level bonuses to skills ... which can go above 99 to
 * increase the scaling passive bonuses"): Apotheosis affixes and Rhev Boul's knacks, read in Exile Core's
 * {@code SkillLevels}. Trained levels still stop at 99; bonus levels carry the same line on past it, so +20 on a 99
 * gives about 1.2 times the figure. They feed this bonus only, never perks, gates or the character level.
 */
public final class FlatBonus {
    private FlatBonus() {}

    /** The share of the level-99 figure reached at {@code level} (0 at 1, 1 at 99). */
    public static double scale(int level) {
        return Math.max(0, Math.min(XpCurve.MAX_LEVEL, level) - 1) / (double) (XpCurve.MAX_LEVEL - 1);
    }

    /**
     * The share at a trained {@code level} (capped at 99) plus {@code bonusLevels} from gear, which carry the same line
     * past 99 uncapped. Negative bonus levels count as none.
     */
    public static double scale(int level, int bonusLevels) {
        int trained = Math.min(XpCurve.MAX_LEVEL, Math.max(1, level));
        return (trained + Math.max(0, bonusLevels) - 1) / (double) (XpCurve.MAX_LEVEL - 1);
    }

    /** The bonus at a level, given its value at 99 (0.5 for +50%). */
    public static double at(double at99, int level) {
        return at99 * scale(level);
    }

    /** {@link #at(double, int)} with bonus levels from gear on top. */
    public static double at(double at99, int level, int bonusLevels) {
        return at99 * scale(level, bonusLevels);
    }
}
