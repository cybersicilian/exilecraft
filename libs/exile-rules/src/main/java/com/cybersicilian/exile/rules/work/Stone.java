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
    /** The most water the trough holds, in cuts. */
    public static final int WATER_MAX = 64;

    /** A bucket, in millibuckets. */
    public static final int BUCKET_MB = 1000;

    private Stone() {}

    /**
     * The trough keeps its water in parts, so a pipe's millibuckets and a bucket's cuts both count exactly (#2681):
     * a cut is {@link #BUCKET_MB} parts and a millibucket {@link #WATER_CUTS} parts, so a bucket is
     * {@link #WATER_CUTS} cuts. {@code mb} millibuckets in parts.
     */
    public static int waterParts(int mb) {
        return mb * WATER_CUTS;
    }

    /** Parts one cut spends; the most parts the trough holds ({@link #WATER_MAX} cuts). */
    public static final int CUT_PARTS = BUCKET_MB, TROUGH_PARTS = WATER_MAX * BUCKET_MB;

    /** Millibuckets the trough still takes, holding {@code parts}. */
    public static int roomMb(int parts) {
        return Math.max(0, (TROUGH_PARTS - parts) / WATER_CUTS);
    }

    /** Gravel the {@code cut}-th block cut leaves: one at every {@link #GRIT_CUTS}-th. */
    public static int offcuts(int cut) {
        return cut > 0 && cut % GRIT_CUTS == 0 ? 1 : 0;
    }
}
