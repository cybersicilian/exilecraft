package com.cybersicilian.exile_wilderness.entity.sea;

import java.util.function.IntPredicate;

/** A water-connected floor within reach of a swimming animal. Offsets are measured downward. */
final class BottomHabitat {
    static final int REACH = 8;
    static final int DEEPEST_WATER_CEILING = -900;

    private BottomHabitat() {}

    static boolean contains(int y, IntPredicate water, IntPredicate solid) {
        if (y >= DEEPEST_WATER_CEILING || !water.test(0)) return false;
        for (int distance = 1; distance <= REACH; distance++) {
            if (solid.test(distance)) return true;
            if (!water.test(distance)) return false;
        }
        return false;
    }
}
