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

    /** Ordinary mobs count at most this many players near (docs/progression/balance.md § Multiplayer, #2476). */
    public static final int PARTY_MOB_CAP = 4;
    /** Per extra player near a spawn: health x(1 + this), so four players face x1.75. */
    public static final double PARTY_MOB_HEALTH = 0.25;
    /** Per extra player near a spawn: the pack grows by this share (+35% each, so x2.05 for four). */
    public static final double PARTY_MOB_GROUP = 0.35;

    /** The extra players an ordinary mob counts: the players near it at spawn, less one, capped at {@link #PARTY_MOB_CAP}. */
    public static int partyExtras(int players) {
        return Math.max(0, Math.min(PARTY_MOB_CAP, players) - 1);
    }

    /** Health factor for an ordinary mob spawned with this many players near (damage is never scaled). */
    public static double partyMobHealth(int players) {
        return 1 + PARTY_MOB_HEALTH * partyExtras(players);
    }

    /**
     * How many extra mobs join one spawned with this many players near, for a uniform roll in [0, 1): the whole part of
     * the pack's growth always, the fraction by chance, so a pack grows by {@link #PARTY_MOB_GROUP} per extra player on average.
     */
    public static int partyMobJoiners(int players, double unit) {
        double extra = PARTY_MOB_GROUP * partyExtras(players);
        int whole = (int) Math.floor(extra);
        return whole + (unit < extra - whole ? 1 : 0);
    }

    /** The act whose band contains this level (the lowest such act). */
    public static int actForLevel(int level) {
        for (int act = 0; act < ACT_BANDS.length; act++) if (level <= ACT_BANDS[act][1]) return act;
        return ACT_BANDS.length - 1;
    }
}
