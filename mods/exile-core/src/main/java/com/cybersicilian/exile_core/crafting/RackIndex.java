package com.cybersicilian.exile_core.crafting;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Supplier;

/** Server thread. A bounded number of layouts, retaining ordered references only, never a station or player. */
final class RackIndex<K, T> {
    private static final int LIMIT = 16;
    private final LinkedHashMap<K, List<T>> entries = new LinkedHashMap<>(16, 0.75f, true);
    private Object edition;

    void clear() {
        edition = null;
        entries.clear();
    }

    List<T> get(Object recipes, K layout, Supplier<List<T>> build) {
        if (edition != recipes) {
            clear();
            edition = recipes;
        }
        var found = entries.get(layout);
        if (found != null) return found;
        var ordered = List.copyOf(build.get());
        if (entries.size() == LIMIT) entries.pollFirstEntry();
        entries.put(layout, ordered);
        return ordered;
    }
}
