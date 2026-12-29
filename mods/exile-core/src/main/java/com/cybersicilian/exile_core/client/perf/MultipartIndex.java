package com.cybersicilian.exile_core.client.perf;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.function.Function;

/** Keep canonical models only while another owner needs them. The selector list
 * retains the children, and the model retains that list, so both edges are weak. */
public final class MultipartIndex {
    private MultipartIndex() {}

    private static final int SHARD_BITS = 5;
    private static final int SLOTS = 128;
    private static volatile Shard[] generation = empty();

    private static Shard[] empty() {
        var result = new Shard[1 << SHARD_BITS];
        for (int i = 0; i < result.length; i++) result[i] = new Shard();
        return result;
    }

    public static void reload() { generation = empty(); }

    public static Object model(Object selectors, Function<Object, Object> create) {
        var shards = generation;
        int hash = selectors.hashCode();
        hash ^= hash >>> 16;
        return shards[hash & (shards.length - 1)].model(selectors, create, (hash >>> SHARD_BITS) & (SLOTS - 1));
    }

    private record Entry(WeakReference<Object> key, WeakReference<Object> model) {
        Object match(Object selectors) {
            var original = key.get();
            return original != null && selectors.equals(original) ? model.get() : null;
        }
    }

    private static final class Shard {
        private final AtomicReferenceArray<Entry> slots = new AtomicReferenceArray<>(SLOTS);
        private WeakHashMap<Object, WeakReference<Object>> collisions;

        Object model(Object selectors, Function<Object, Object> create, int slot) {
            var entry = slots.get(slot);
            if (entry != null) {
                var live = entry.match(selectors);
                if (live != null) return live;
            }
            return find(selectors, create, slot);
        }

        private synchronized Object find(Object selectors, Function<Object, Object> create, int slot) {
            var current = slots.get(slot);
            if (current != null) {
                var live = current.match(selectors);
                if (live != null) return live;
            }
            if (collisions != null) {
                var ref = collisions.get(selectors);
                if (ref != null) {
                    var live = ref.get();
                    if (live != null) return live;
                    // Rekey the replacement to its own list even if an equal old list survives.
                    collisions.remove(selectors);
                }
            }
            var built = create.apply(selectors);
            if (built == null) return null;
            // A child factory may itself have baked a different model.
            current = slots.get(slot);
            if (current == null || current.model.refersTo(null) || current.key.refersTo(null)) {
                slots.set(slot, new Entry(new WeakReference<>(selectors), new WeakReference<>(built)));
            } else {
                if (collisions == null) collisions = new WeakHashMap<>();
                collisions.put(selectors, new WeakReference<>(built));
            }
            return built;
        }
    }
}
