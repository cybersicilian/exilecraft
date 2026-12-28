package com.cybersicilian.exile_core.client.perf;

import com.google.common.collect.ImmutableMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Share immutable text across dictionaries without retaining another dictionary or a global pool. */
public final class SharedText {
    private SharedText() {}

    public static Map<String, String> snapshot(Map<String, String> primary, Map<String, String> fallback) {
        // Don't enumerate lazy translations or replace an editable dictionary.
        if (primary == fallback || !(fallback instanceof ImmutableMap) || fallback.isEmpty()
                || (primary.getClass() != HashMap.class && !(primary instanceof ImmutableMap))
                || primary.isEmpty()) return fallback;

        var pool = new ObjectOpenHashSet<String>(2 * primary.size(), 0.85f);
        primary.forEach((key, value) -> {
            pool.add(key);
            pool.add(value);
        });
        // Preserve insertion order and a detached read-only Map. Avoid a power-of-two
        // expansion when the arrays would approach the cost of individual entries.
        int size = fallback.size();
        if ((Boolean.getBoolean("exilecraft.compact") || Boolean.getBoolean("exilecraft.experiment.shared")) && Boolean.getBoolean("exilecraft.experiment.denseFallback")
                && size >= 4096 && size <= 1_000_000 && 16L * HashCommon.arraySize(size, 0.8f) < 26L * size) {
            var dense = new Object2ObjectLinkedOpenHashMap<String, String>(size, 0.8f);
            fallback.forEach((key, value) -> dense.put(pool.addOrGet(key), pool.addOrGet(value)));
            return Collections.unmodifiableMap(dense);
        }
        var copy = ImmutableMap.<String, String>builderWithExpectedSize(fallback.size());
        fallback.forEach((key, value) -> copy.put(pool.addOrGet(key), pool.addOrGet(value)));
        return copy.buildOrThrow();
    }
}
