package com.cybersicilian.exile.rules;

/**
 * Small skill rules from the Skills and perks tab: grid rings by tier level, firsts and combat level gaps. Nothing
 * temporarily boosts a skill level (third draft).
 */
public final class SkillRules {
    /** Tier levels 20, 45 and 70 open grid rings 4, 5 and 6 at the skill's stations; below 20 the ring cap is 3. */
    public static final int[] TIER_LEVELS = {20, 45, 70};
    /** The first time you make an item, cook a dish, fill a bestiary stage or catch a species pays five times. */
    public static final double FIRST_MULTIPLIER = 5.0;
    /** Legendary: a skill at 99 drops back to this level. */
    public static final int LEGENDARY_RESET_LEVEL = 15;
    /** A background's head start: its two skills begin here instead of 1. */
    public static final int HEAD_START_LEVEL = 5;
    /** Each level a monster sits above (or below) your weapon skill changes its XP by this share. */
    public static final double LEVEL_GAP_STEP = 0.05;
    public static final double LEVEL_GAP_MIN = 0.1;
    public static final double LEVEL_GAP_MAX = 2.0;

    /** Felling pays per tree, not per log: XP grows with the square root of its logs and stops at this many logs' worth. */
    public static final int FELLING_XP_LOG_CAP = 400;

    private SkillRules() {}

    /**
     * Logging XP for felling one whole tree of {@code logs} logs, given the XP of a single log. A sapling-sized tree
     * pays about one log's XP per log; a giant redwood of thousands of logs pays at most sqrt(cap) x 4 logs' worth, so
     * one tree never levels the skill.
     */
    public static double fellingXp(int logs, double xpPerLog) {
        if (logs <= 0 || xpPerLog <= 0) return 0;
        int counted = Math.min(logs, FELLING_XP_LOG_CAP);
        return xpPerLog * (counted <= 16 ? counted : 16 + 4 * (Math.sqrt(counted) - 4));
    }

    /** The grid ring cap a skill's base level gives at its stations (3 to 6). */
    public static int ringCap(int baseLevel) {
        int ring = 3;
        for (int tier : TIER_LEVELS) if (baseLevel >= tier) ring++;
        return ring;
    }

    /**
     * Combat XP by level gap: monsters below your weapon skill's level give less and less, monsters above give more.
     * At the same level the factor is 1. The monster's level is on the 1 to 999 scale and the skill's on 1 to 99, so the
     * gap is read on the skill's scale: the monster's level over {@link Scaling#SKILL_SCALE} (#1835).
     */
    public static double levelGapFactor(int monsterLevel, int skillLevel) {
        double f = 1.0 + LEVEL_GAP_STEP * (monsterLevel / (double) Scaling.SKILL_SCALE - skillLevel);
        return Math.max(LEVEL_GAP_MIN, Math.min(LEVEL_GAP_MAX, f));
    }
}
