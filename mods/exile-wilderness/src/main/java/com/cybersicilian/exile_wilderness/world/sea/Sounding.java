package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.world.sky.Lift;

/**
 * How far the deep sea floor is sunk (docs/oceans.md, "Wave 3: the deep"), in blocks: the Welkin's {@link Lift} turned
 * over. Ground at or over {@code from} is left alone, so land, coasts and the shelf keep their shape; under it the
 * floor drops by {@code drop × clamp((from - h) / span, 0, 1) ^ power}, and eases onto {@code floor} over the last
 * {@code ease} blocks instead of stopping on it, so the deepest basins are rolling ground and not a flat pan. Nothing
 * is ever raised. Pure arithmetic, so the unit tests hold it without the game; {@link Deepened} applies it to a
 * terrain offset.
 *
 * <p>{@code floor} is where this world's sea may not go deeper: in the overworld, clear of the lava the generator
 * pours under y -54 and of the bedrock. A sea that runs on into a dimension below (docs/fathom.md) lowers it.
 */
public record Sounding(double from, double span, double drop, double power, double floor, double ease) {
    /** The pack's deeps: the shelf ends 23 under the waves; the floor falls up to 62 more and never passes y -40. */
    public static final Sounding DEFAULT = new Sounding(40, 26, 62, 1.5, -40, 14);

    /** The ground height h sunk. */
    public double sink(double h) {
        if (h >= from || span <= 0) {
            return h;
        }
        double sunk = h - drop * Math.pow(Math.min((from - h) / span, 1.0), power);
        double knee = floor + ease;
        if (ease > 0 && sunk < knee) {
            sunk = floor + ease * Math.exp((sunk - knee) / ease);
        } else if (ease <= 0) {
            sunk = Math.max(sunk, floor);
        }
        return Math.min(h, sunk);
    }

    /** An offset sunk. */
    public double sinkOffset(double offset) {
        return sink(Lift.height(offset)) / Lift.BLOCKS_PER_OFFSET - 1.0;
    }
}
