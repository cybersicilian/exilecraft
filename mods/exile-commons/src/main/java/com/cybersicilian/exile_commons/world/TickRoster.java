package com.cybersicilian.exile_commons.world;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

/** Shared within a tick only. Replacing a settlement immediately invalidates its roster. */
final class TickRoster<T, R> {
    private final Map<T, R> byTown = new IdentityHashMap<>();
    private int tick;

    R get(int now, T town, Function<T, R> read) {
        if (tick != now) {
            clear();
            tick = now;
        }
        return byTown.computeIfAbsent(town, read);
    }

    void clear() { byTown.clear(); }
}
