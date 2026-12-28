package com.cybersicilian.exile_core.client.perf;

import com.google.common.collect.ForwardingMap;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Per-owner, initially empty map. Forward views and mutations to the same backing map for its lifetime. */
public final class DeferredHashMap<K, V> extends ForwardingMap<K, V> {
    private volatile Map<K, V> backing;

    @Override
    protected Map<K, V> delegate() {
        var current = backing;
        return current != null ? current : initialize();
    }

    // A lookup does not need to allocate. Views have to stay live, so always bind them to the actual map.
    private Map<K, V> read() {
        var current = backing;
        return current != null ? current : Collections.emptyMap();
    }

    @Override public boolean isEmpty() { return read().isEmpty(); }
    @Override public int size() { return read().size(); }
    @Override public V get(Object key) { return read().get(key); }
    @Override public boolean containsKey(Object key) { return read().containsKey(key); }
    @Override public boolean containsValue(Object value) { return read().containsValue(value); }
    @Override public V getOrDefault(Object key, V fallback) { return read().getOrDefault(key, fallback); }

    private synchronized Map<K, V> initialize() {
        if (backing == null) backing = new HashMap<>();
        return backing;
    }
}
