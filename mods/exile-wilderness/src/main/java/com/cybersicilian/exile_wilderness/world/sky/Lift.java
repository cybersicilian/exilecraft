package com.cybersicilian.exile_wilderness.world.sky;

/**
 * How high ground is lifted (docs/welkin.md, "Mountains of a certain size"), in blocks: ground under {@code from} is
 * left alone and the rest rises by {@code rise × clamp((h - from) / span, 0, 1) ^ power}, so only mountains of a
 * certain size reach the clouds and the greatest go far past the build limit. Pure arithmetic, so the unit tests hold
 * it without the game; {@link Uplift} applies it to a terrain offset.
 */
public record Lift(double from, double span, double rise, double power) {
    /** Blocks of ground per unit of terrain offset: vanilla's and Tectonic's overworlds put the ground near 128 × (1 + offset). */
    public static final double BLOCKS_PER_OFFSET = 128.0;
    /** The pack's lift: from 240, full after 128 more, up to 780 blocks, eased in. */
    public static final Lift DEFAULT = new Lift(240, 128, 780, 1.6);

    /** The ground height h lifted. */
    public double lift(double h) {
        if (h <= from || span <= 0) {
            return h;
        }
        return h + rise * Math.pow(Math.min((h - from) / span, 1.0), power);
    }

    /** An offset lifted. */
    public double liftOffset(double offset) {
        return lift(height(offset)) / BLOCKS_PER_OFFSET - 1.0;
    }

    /** Where the ground lies for an offset. */
    public static double height(double offset) {
        return BLOCKS_PER_OFFSET * (1.0 + offset);
    }
}
