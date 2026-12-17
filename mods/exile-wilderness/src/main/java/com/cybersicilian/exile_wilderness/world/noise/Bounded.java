package com.cybersicilian.exile_wilderness.world.noise;

import java.util.List;
import net.minecraft.world.level.levelgen.DensityFunction;

/** A density function that can say what its values are limited to without being read ({@link DensityBounds}). */
public interface Bounded extends DensityFunction {
    /** The density functions it reads; a single one, where {@link #lower} and {@link #upper} are worked out from it. */
    List<DensityFunction> reads();

    /** True when it doesn't look at the height itself: if what it reads is the same all the way up a column, so is it. */
    boolean heightFree();

    /** No value is under this between heights y0 and y1, where what it reads is never under {@code read}. */
    default double lower(double read, int y0, int y1) {
        return minValue();
    }

    /** No value is over this between heights y0 and y1, where what it reads is never over {@code read}. */
    default double upper(double read, int y0, int y1) {
        return maxValue();
    }
}
