package com.cybersicilian.exile.rules;

/**
 * A skill's foundation: the one skill it is built on (Gunsmithing on Smithing, Enchanting on Arcana), named by its skill
 * table ({@link Skill#foundation()}, docs/progression/skill-importance.md § Foundations). Ian, 2026-12-03, by card: "one
 * link, both ways", up to +25%, a soft brake. While the foundation is ahead the skill learns faster, up to
 * {@link #MAX_BOOST} more at a gap of {@link #FULL_BOOST_GAP} levels. Once the skill runs more than {@link #FREE_LEAD}
 * levels past its foundation, its XP slows by {@link #BRAKE_PER_LEVEL} a level (half speed 40 past it), never below {@link #BRAKE_FLOOR}: it
 * still trains, only slowly, until the foundation catches up. A Legendary foundation counts as 99.
 */
public final class Foundation {
    /** The most a foundation far ahead speeds learning: +25%. */
    public static final double MAX_BOOST = 0.25;
    /** The foundation's lead, in levels, that gives the whole {@link #MAX_BOOST}. */
    public static final int FULL_BOOST_GAP = 50;
    /** How far a skill may run past its foundation before the brake starts. */
    public static final int FREE_LEAD = 20;
    /** How much each level past {@link #FREE_LEAD} slows the skill's XP. */
    public static final double BRAKE_PER_LEVEL = 0.025;
    /** The slowest a skill ever trains for being ahead of its foundation (from 50 levels past its foundation). */
    public static final double BRAKE_FLOOR = 0.25;

    private Foundation() {}

    /** The XP factor for a skill at {@code level} whose foundation is at {@code foundationLevel}: 0.25 to 1.25. */
    public static double factor(int level, int foundationLevel) {
        int lead = foundationLevel - level;
        if (lead > 0) return 1 + MAX_BOOST * Math.min(lead, FULL_BOOST_GAP) / FULL_BOOST_GAP;
        int over = -lead - FREE_LEAD;
        return over <= 0 ? 1 : Math.max(BRAKE_FLOOR, 1 - BRAKE_PER_LEVEL * over);
    }

    /** The XP factor for {@code skill} as {@code p} stands; 1 for a skill with no foundation. */
    public static double factor(Progress p, Skill skill) {
        return skill.foundation()
                .map(f -> factor(p.level(skill), p.legendary(f) > 0 ? XpCurve.MAX_LEVEL : p.level(f)))
                .orElse(1.0);
    }
}
