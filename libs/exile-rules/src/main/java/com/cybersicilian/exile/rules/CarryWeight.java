package com.cybersicilian.exile.rules;

/**
 * How heavy a block is to lift and carry whole (Carry On, gated by Construction; #298). Construction unlocks each class
 * as a verb: lift light things at 1, a full chest or a skill station at 20, a machine or a vault at 40. Setting a block
 * down at least {@link #MIN_MOVE} blocks from where it was lifted pays Construction XP by its class, once per move.
 *
 * <p>A block's class comes from its {@code exile:carry/*} tag when it has one, else from its hardness. Either way, what
 * a container holds can only make it heavier: any stacks make it at least medium, a full chest's worth makes it heavy.
 */
public enum CarryWeight {
    LIGHT(1, 2), MEDIUM(20, 5), HEAVY(40, 10);

    /** Blocks between pickup and set-down (straight line) before a move pays. */
    public static final double MIN_MOVE = 8;
    /** Hardness at or above which an untagged block is medium (a furnace is 3.5, a chest 2.5) or heavy (an anvil). */
    public static final float MEDIUM_HARDNESS = 3, HEAVY_HARDNESS = 5;
    /** Stacks held at or above which a container is medium or heavy (a single chest has 27 slots). */
    public static final int MEDIUM_STACKS = 1, HEAVY_STACKS = 27;

    /** The Construction level that unlocks lifting this class. */
    public final int level;
    /** Construction XP for one move of at least {@link #MIN_MOVE} blocks. */
    public final double xp;

    CarryWeight(int level, double xp) {
        this.level = level;
        this.xp = xp;
    }

    /** Lowercase id, also the tag path under {@code exile:carry/}. */
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    public boolean liftableAt(int constructionLevel) { return constructionLevel >= level; }

    public static CarryWeight heavier(CarryWeight a, CarryWeight b) { return a.ordinal() >= b.ordinal() ? a : b; }

    /**
     * The class of a block.
     *
     * @param tagged its heaviest {@code exile:carry/*} tag, or null when it has none
     * @param hardness its destroy time; negative (unbreakable) counts as heavy
     * @param stacks the non-empty slots it holds; 0 for a block that holds nothing
     */
    public static CarryWeight of(CarryWeight tagged, float hardness, int stacks) {
        CarryWeight base = tagged != null ? tagged : byHardness(hardness);
        return heavier(base, stacks >= HEAVY_STACKS ? HEAVY : stacks >= MEDIUM_STACKS ? MEDIUM : LIGHT);
    }

    static CarryWeight byHardness(float hardness) {
        if (hardness < 0 || hardness >= HEAVY_HARDNESS) return HEAVY;
        return hardness >= MEDIUM_HARDNESS ? MEDIUM : LIGHT;
    }

    /** Whether a set-down this far (in blocks, straight line) from the pickup pays. */
    public static boolean pays(double distanceSq) { return distanceSq >= MIN_MOVE * MIN_MOVE; }
}
