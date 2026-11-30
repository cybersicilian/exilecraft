package com.cybersicilian.exile.rules;

/** meals x home, clamped (design bible: 0.5x to 6x). */
public final class XpMultiplier {
    private XpMultiplier() {}

    /** A half of the multiplier that neither helps nor hurts. */
    public static final double NEUTRAL = 1.0;

    public static double of(double meals, double home, RulesConfig cfg) {
        return Math.max(cfg.multiplierMin(), Math.min(cfg.multiplierMax(), meals * home));
    }

    /** With bodily needs off (a Goety lich, #669) the meals half is {@link #NEUTRAL}, so the home alone decides. */
    public static double of(double meals, double home, boolean needsOff, RulesConfig cfg) {
        return of(needsOff ? NEUTRAL : meals, home, cfg);
    }

    /** XP actually awarded for an action, rounded down; zero calories stops skill gain. */
    public static long award(double baseXp, double multiplier, boolean hasCalories) {
        return (long) Math.floor(earned(baseXp, multiplier, hasCalories));
    }

    /** XP an action earns before rounding ({@link XpCarry} keeps the fraction); zero calories stops skill gain. */
    public static double earned(double baseXp, double multiplier, boolean hasCalories) {
        return !hasCalories || baseXp <= 0 ? 0 : baseXp * multiplier;
    }

    /** As {@link #earned(double, double, boolean)}, but with bodily needs off calories no longer gate skill gain. */
    public static double earned(double baseXp, double multiplier, boolean hasCalories, boolean needsOff) {
        return earned(baseXp, multiplier, hasCalories || needsOff);
    }

    /** As {@link #award(double, double, boolean)}, but with bodily needs off calories no longer gate skill gain. */
    public static long award(double baseXp, double multiplier, boolean hasCalories, boolean needsOff) {
        return award(baseXp, multiplier, hasCalories || needsOff);
    }
}
