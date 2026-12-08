package com.cybersicilian.exile.rules.work;

/**
 * The stone ladder's rungs (docs/progression/processing-ladders.md § Stone). The stonecutting recipe (the mason
 * table's side) is the baseline: a rung cuts a block into what that recipe gives, never more, so a rung adds a verb
 * and a pace, not a better yield.
 * <ul>
 *   <li>{@link #MASON_TABLE} (Act 0): one block laid on the mason table, six chisel strokes to dress its face, the
 *       chisel wears. Rough rubble (cobblestone) is dressed too, which the cutting menu can't do.</li>
 *   <li>{@link #CRANK_STONE_SAW} (Act 1): a stack on the bed, three turns of the crank a block, cut into slabs or tiles.
 *       Its frame saw cuts with wet sand: one sand lasts {@link #GRIT_CUTS} blocks and one bucket of water
 *       {@link #WATER_CUTS}; every {@link #GRIT_CUTS} blocks leave one gravel of offcuts.</li>
 * </ul>
 * After them, Create's mechanical saw runs the same stonecutting recipes, unattended.
 */
public final class Stone {
    public static final Rung MASON_TABLE = new Rung("mason_table", 6, 1, 1, 0, 1);
    public static final Rung CRANK_STONE_SAW = new Rung("crank_stone_saw", 3, 1, 1, 0, 64);
    /** Blocks one sand cuts (and the blocks a gravel of offcuts takes); blocks one bucket of water cuts. */
    public static final int GRIT_CUTS = 8, WATER_CUTS = 16;
    /** The most sand and water the saw holds, in cuts. */
    public static final int GRIT_MAX = 64, WATER_MAX = 64;

    private Stone() {}

    /** Cuts left after adding one feed worth {@code per} cuts to {@code have}; {@code have} when it would pass {@code max}. */
    public static int feed(int have, int per, int max) {
        return have + per > max ? have : have + per;
    }

    /** Gravel the {@code cut}-th block cut leaves: one at every {@link #GRIT_CUTS}-th. */
    public static int offcuts(int cut) {
        return cut > 0 && cut % GRIT_CUTS == 0 ? 1 : 0;
    }
}
