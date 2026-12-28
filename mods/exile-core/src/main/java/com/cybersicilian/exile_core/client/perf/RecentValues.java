package com.cybersicilian.exile_core.client.perf;

import com.google.common.cache.CacheBuilder;
import com.google.common.collect.ForwardingMap;
import java.util.Map;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

/** Private computeIfAbsent cache. Keep recent values hot and reuse older ones while any consumer holds them. */
public final class RecentValues<K, V> extends ForwardingMap<K, V> {
    private final ConcurrentMap<K, V> hot;
    private final ConcurrentMap<K, V> live = CacheBuilder.newBuilder().concurrencyLevel(1).weakValues().<K, V>build().asMap();

    public RecentValues(int capacity) {
        hot = CacheBuilder.newBuilder().concurrencyLevel(1).maximumSize(capacity).<K, V>build().asMap();
    }

    @Override protected Map<K, V> delegate() { return live; }

    @Override public V computeIfAbsent(K key, Function<? super K, ? extends V> bake) {
        var found = hot.get(key);
        if (found != null) return found;
        var value = live.computeIfAbsent(key, bake);
        if (value != null) hot.put(key, value);
        return value;
    }

    @Override public void clear() {
        hot.clear();
        live.clear();
    }
}
