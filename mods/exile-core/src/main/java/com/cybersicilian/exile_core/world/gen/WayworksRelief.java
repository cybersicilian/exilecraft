package com.cybersicilian.exile_core.world.gen;

import java.util.function.IntBinaryOperator;
import java.util.function.LongFunction;

/**
 * Wayworks' land model for callers that shape their own ground (#3589): the height of a column, in blocks over the
 * model's base, with its crags, hills and channels. The mod that carries the model's weights installs it; without one
 * there is no land, and a caller keeps its own. The model depends only on the seed and the column, so a piece may ask
 * again on any thread and at any later load.
 */
public final class WayworksRelief {
    private static volatile LongFunction<IntBinaryOperator> source = seed -> null;

    private WayworksRelief() {}

    public static void install(LongFunction<IntBinaryOperator> lands) {
        source = lands;
    }

    /** The land of this seed as (x, z) -> height, or null when no model is installed. */
    public static IntBinaryOperator land(long seed) {
        return source.apply(seed);
    }
}
