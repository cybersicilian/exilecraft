package com.cybersicilian.exile_wilderness.entity.sea;

import java.util.function.IntPredicate;

/** Vertical choices in a contiguous water column; offsets are relative to the fish. */
final class OarfishDepth {
    static final int DEEP = 16;
    static final int STEP = 8;
    static final long WARNING = 6000;

    private OarfishDepth() {}

    static boolean storm(boolean thundering, boolean stormNext, long ticks) {
        return thundering || stormNext && ticks >= 0 && ticks < WARNING;
    }

    static boolean deep(IntPredicate water) {
        for (int d = 0; d <= DEEP; d++) if (!water.test(d)) return false;
        return true;
    }

    /** Up in a storm, down when too shallow, otherwise wander. Never target beyond a water gap. */
    static int direction(boolean storm, IntPredicate water) {
        if (storm) {
            int d = 0;
            while (d < STEP && water.test(d + 1)) d++;
            return d;
        }
        if (deep(water)) return Integer.MIN_VALUE;
        int d = 0;
        while (d > -STEP && water.test(d - 1)) d--;
        return d;
    }
}
