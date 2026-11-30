package com.cybersicilian.exile.rules;

/**
 * How many blocks one FTB Ultimine use breaks, by Mining level (gear.md hook 9, #932): the cap is earned by mining.
 * The pack's Ultimine config gives everyone {@link #FLOOR}; Core adds the rest as {@code ftbultimine:max_blocks_modifier}.
 */
public final class UltimineRange {
    /** The config's own cap ({@code pack/config/ftbultimine-server.snbt}), what a level-10 miner has. */
    public static final int FLOOR = 3;
    /** Mining level and the range it opens, rising. */
    private static final int[][] STEPS = {{10, 3}, {30, 8}, {45, 16}, {60, 24}, {70, 32}, {85, 48}, {99, 64}};

    private UltimineRange() {}

    /** The blocks one use breaks at this Mining level: the last step reached, never below {@link #FLOOR}. */
    public static int blocks(int miningLevel) {
        int range = FLOOR;
        for (int[] step : STEPS) if (miningLevel >= step[0]) range = step[1];
        return range;
    }

    /** What Core adds to the config's floor at this level. */
    public static int bonus(int miningLevel) {
        return blocks(miningLevel) - FLOOR;
    }
}
