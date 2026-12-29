package com.cybersicilian.exile_core.ledger.client;

import java.util.function.LongFunction;
import java.util.function.LongSupplier;

/** Charge progressive work only. Drawing the book between slices shouldn't starve later cursors.
 * A writer or item predicate is indivisible. Charge its entire overrun to this frame. */
final class CatalogueFrame {
    static final long BUDGET = 4_000_000L;
    private final LongSupplier clock;
    private long remaining = BUDGET;

    CatalogueFrame(LongSupplier clock) { this.clock = clock; }

    boolean open() { return remaining > 0; }

    /** An expired deadline still lets a stage return its existing results. */
    <T> T step(long limit, LongFunction<T> work) {
        long start = clock.getAsLong();
        T result = work.apply(start + Math.min(limit, Math.max(remaining, 0)));
        remaining -= clock.getAsLong() - start;
        return result;
    }
}
