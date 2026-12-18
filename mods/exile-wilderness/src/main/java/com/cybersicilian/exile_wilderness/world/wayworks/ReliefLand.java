package com.cybersicilian.exile_wilderness.world.wayworks;

import java.util.function.IntBinaryOperator;

/** Wayworks' terrain head as a plain height field, for ground shaped outside the generator (sky isles, #3589). */
public final class ReliefLand {
    private ReliefLand() {}

    /** The model's height at a column for this seed: 3 to 35, crags and hills about 25, channels down to 5. */
    public static IntBinaryOperator of(long seed) {
        Relief relief = Relief.forSeed(seed);
        return relief::height;
    }
}
