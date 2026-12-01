package com.cybersicilian.exile.rules;

/** Level scaling, rarity gates and boss health (design bible: Content design spec). */
public final class Scaling {
    public enum Rarity {
        COMMON(1), UNCOMMON(5), RARE(20), EPIC(36), MYTHIC(55), ANCIENT(75);
        public final int minLevel;
        Rarity(int minLevel) { this.minLevel = minLevel; }
    }

    /** The act level bands, Acts 0..10 (index = act): {min, max}. Act 10 runs 85-100 since #568 folded Act 11 into it. */
    public static final int[][] ACT_BANDS = {
            {1, 5}, {5, 12}, {12, 20}, {20, 28}, {28, 36}, {36, 45}, {45, 55}, {55, 65}, {65, 75}, {75, 85}, {85, 100}
    };

    /** Vanilla's ceiling on {@code generic.max_health}: anything above it is clamped down to it. */
    public static final double VANILLA_MAX_HEALTH = 1024.0;

    /**
     * The pack's ceiling on max health, which Exile Core raises vanilla's to (#1020). Bosses start above 1024 (the
     * Slag Regent's 1400) and party scaling multiplies them further (the Gale Orrery at 480 is 1560 for four), and a
     * hard cap would quietly flatten both. A million matches AttributeFix's ceiling, which third-party bosses are
     * tuned against, and stays far inside a float's exact range for health.
     */
    public static final double MAX_HEALTH_CEILING = 1_000_000.0;

    private Scaling() {}

    /** Monster health and damage multiplier over vanilla: growth^(level - 1). */
    public static double monsterMultiplier(int level, RulesConfig cfg) {
        return Math.pow(cfg.monsterGrowth(), Math.max(0, level - 1));
    }

    /** The highest rarity allowed at an item level. */
    public static Rarity maxRarity(int itemLevel) {
        Rarity best = Rarity.COMMON;
        for (Rarity r : Rarity.values()) if (itemLevel >= r.minLevel) best = r;
        return best;
    }

    /** Boss health for a party: base x (1 + extra x (players - 1)). */
    public static double bossHealth(double baseForFour, int players, RulesConfig cfg) {
        double atFour = 1 + cfg.bossExtraPerPlayer() * 3;
        double perUnit = baseForFour / atFour;
        return perUnit * (1 + cfg.bossExtraPerPlayer() * (Math.max(1, players) - 1));
    }

    /**
     * Health factor for a boss tuned for one player, fought by a party: 1 + extra x (players - 1), so four
     * players face 3.25x at the default 0.75. Used for third-party bosses that have no scaling of their own.
     */
    public static double partyHealthFactor(int players, RulesConfig cfg) {
        return 1 + cfg.bossExtraPerPlayer() * (Math.max(1, players) - 1);
    }

    /** The act whose band contains this level (the lowest such act). */
    public static int actForLevel(int level) {
        for (int act = 0; act < ACT_BANDS.length; act++) if (level <= ACT_BANDS[act][1]) return act;
        return ACT_BANDS.length - 1;
    }
}
