package com.cybersicilian.exile_core.ui.client.dusk;

import java.util.function.IntUnaryOperator;

/** A contiguous slice. Grow alternately on both sides, using spare space at either end. */
record TabWindow(int first, int end, int width) {
    static TabWindow fit(int count, int active, int limit, IntUnaryOperator size) {
        int first = active, end = active + 1, width = size.applyAsInt(active);
        for (;;) {
            boolean left = first > 0 && width + size.applyAsInt(first - 1) <= limit;
            boolean right = end < count && width + size.applyAsInt(end) <= limit;
            if (!left && !right) return new TabWindow(first, end, width);
            if (left && (!right || active - first < end - active)) width += size.applyAsInt(--first);
            else width += size.applyAsInt(end++);
        }
    }
}
