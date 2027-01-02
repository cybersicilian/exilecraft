package com.cybersicilian.exile_core.data;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/**
 * A loaded table needs the exact variant path and one reference to its payload.
 * Keep each namespace once. Entries can point at the same immutable payload without
 * depending on registry order, loaded mods, tag membership or the spelling of a path.
 * Populated by a reload and read afterwards. Never serialize this index.
 */
final class VariantTable<V> {
    private final Map<String, Map<String, V>> groups = new Object2ObjectOpenHashMap<>();
    private int size;

    void put(ResourceLocation id, V value) {
        Objects.requireNonNull(value);
        var group = groups.computeIfAbsent(id.getNamespace(), key -> new Object2ObjectOpenHashMap<>(4));
        if (group.put(id.getPath(), value) == null) size++;
    }

    V get(ResourceLocation id) {
        if (id == null) return null;
        var group = groups.get(id.getNamespace());
        return group == null ? null : group.get(id.getPath());
    }

    int size() { return size; }

    void clear() {
        groups.clear();
        size = 0;
    }
}
