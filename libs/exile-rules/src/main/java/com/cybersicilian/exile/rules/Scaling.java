package com.cybersicilian.exile.rules;

/** Level scaling, rarity gates and boss health (design bible: Content design spec). */
public final class Scaling {
    public enum Rarity {
        COMMON(1), UNCOMMON(50), RARE(200), EPIC(360), MYTHIC(550), ANCIENT(750);
        public final int minLevel;
        Rarity(int minLevel) { this.minLevel = minLevel; }
    }

    /** The top of the one level scale mobs, items, places and the character share (Ian's card, 2026-12-06; #1835). */
    public static final int MAX_LEVEL = 999;
    /** A skill level (1 to 99) reads on the level scale times this: skill 36 stands with level 360 foes. */
    public static final int SKILL_SCALE = 10;

    /**
     * The act level bands, Acts 0..10 (index = act): {min, max}, on the 1 to 999 scale (#1835: the old 1-100 bands times
     * ten, lining up with the globe's ring_levels). Act 10 runs 850-999 since #568 folded Act 11 into it.
     */
    public static final int[][] ACT_BANDS = {
            {1, 50}, {50, 120}, {120, 200}, {200, 280}, {280, 360}, {360, 450}, {450, 550}, {550, 650}, {650, 750}, {750, 850}, {850, 999}
    };

    /** Where a skill level (1 to 99) stands on the level scale: times {@link #SKILL_SCALE}, at least 1. */
    public static int levelOfSkill(int skill) {
        return Math.max(1, Math.min(MAX_LEVEL, skill * SKILL_SCALE));
    }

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

    /** Monster health and damage multiplier over vanilla: growth per {@link #SKILL_SCALE} levels, growth^((level - 1) / 10). */
    public static double monsterMultiplier(int level, RulesConfig cfg) {
        return Math.pow(cfg.monsterGrowth(), Math.max(0, level - 1) / (double) SKILL_SCALE);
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

    /** Per extra player near a spawn: the chance to become an elite (Apotheosis) rises by this many points (#2484). */
    public static final double PARTY_ELITE_CHANCE = 0.05;

    /** An elite chance with this many players near: plus {@link #PARTY_ELITE_CHANCE} per extra player, at most 1. */
    public static double partyEliteChance(double chance, int players) {
        return Math.min(1.0, chance + PARTY_ELITE_CHANCE * partyExtras(players));
    }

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
