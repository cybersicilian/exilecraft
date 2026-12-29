package com.cybersicilian.exile_core.storage;

import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** A short-lived view of live handlers, valid only inside one synchronous deposit. */
final class DepositTargets<T> implements Supplier<T> {
    private final Supplier<T> discover;
    private final LongSupplier revision;
    private long seen;
    private T targets;

    DepositTargets(Supplier<T> discover, LongSupplier revision) {
        this.discover = discover;
        this.revision = revision;
    }

    void invalidate() { targets = null; }

    @Override public T get() {
        long current = revision.getAsLong();
        if (targets == null || seen != current) {
            targets = discover.get();
            seen = current;
        }
        return targets;
    }
}
