package com.cybersicilian.exile_core.storage.nearby;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** One reader's ordered display counts. Zero removes an item in a patch. This never authorizes a transfer. */
public record NearbySnapshot(int revision, int reach, Map<ResourceLocation, Long> items) {
    public static final NearbySnapshot EMPTY = new NearbySnapshot(0, 0, Map.of());

    NearbyStorage.Contents update(int radius, Map<ResourceLocation, Long> now) {
        int next = revision == Integer.MAX_VALUE ? 1 : revision + 1;
        if (revision != 0 && radius == reach) {
            var edits = new LinkedHashMap<ResourceLocation, Long>();
            for (var id : items.keySet()) if (!now.containsKey(id)) edits.put(id, 0L);
            for (var entry : now.entrySet()) {
                if (!entry.getValue().equals(items.get(entry.getKey()))) edits.put(entry.getKey(), entry.getValue());
            }
            // Equal counts sort in source order. Fall back to a replacement if a patch would reorder them.
            if (edits.isEmpty() && sameOrder(items, now)) return null;
            if (edits.size() < now.size() && sameOrder(merge(edits), now))
                return new NearbyStorage.Contents(radius, edits, revision, next);
        }
        return new NearbyStorage.Contents(radius, now, 0, next);
    }

    private static boolean sameOrder(Map<ResourceLocation, Long> a, Map<ResourceLocation, Long> b) {
        if (a.size() != b.size()) return false;
        var expected = b.keySet().iterator();
        for (var key : a.keySet()) if (!key.equals(expected.next())) return false;
        return true;
    }

    private Map<ResourceLocation, Long> merge(Map<ResourceLocation, Long> changes) {
        var result = new LinkedHashMap<>(items);
        changes.forEach((id, count) -> {
            if (count == 0) result.remove(id);
            else result.put(id, count);
        });
        return result;
    }

    /** A missed baseline must be replaced before showing another patch. */
    public NearbySnapshot apply(NearbyStorage.Contents message) {
        if (message.base() != 0 && message.base() != revision) return null;
        return new NearbySnapshot(message.revision(), message.reach(),
                message.base() == 0 ? message.items() : merge(message.items()));
    }
}
