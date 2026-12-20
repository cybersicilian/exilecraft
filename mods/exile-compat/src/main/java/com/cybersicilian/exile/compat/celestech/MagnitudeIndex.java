package com.cybersicilian.exile.compat.celestech;

import java.util.function.IntToDoubleFunction;

/** Exclusive upper bound on indices that can pass a brightness threshold, in original draw order. */
public final class MagnitudeIndex {
    private final float[] minimum;

    public MagnitudeIndex(int count, IntToDoubleFunction magnitude) {
        minimum = new float[count];
        float best = Float.POSITIVE_INFINITY;
        for (int i = count - 1; i >= 0; i--) {
            float value = (float) magnitude.applyAsDouble(i);
            // A NaN is never rejected by the original greater-than test.
            best = Float.isNaN(value) ? Float.NEGATIVE_INFINITY : Math.min(best, value);
            minimum[i] = best;
        }
    }

    public int limit(float threshold) {
        int lo = 0, hi = minimum.length;
        if (hi == 0 || !(minimum[hi - 1] > threshold)) return hi;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (minimum[mid] > threshold) hi = mid;
            else lo = mid + 1;
        }
        return lo;
    }
}
