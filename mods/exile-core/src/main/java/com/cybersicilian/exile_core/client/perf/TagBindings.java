package com.cybersicilian.exile_core.client.perf;

import java.util.*;

/** Scratch storage for a single registry bind. Only the immutable snapshots escape. */
public final class TagBindings<K, T> extends IdentityHashMap<K, List<T>> {
    private final Row<?>[] pool;

    public TagBindings(int size) {
        super(size);
        pool = new Row<?>[Math.clamp(Integer.highestOneBit(size), 16, 16384)];
    }

    public static <T> ArrayList<T> row(Map<?, ?> batch) {
        return batch instanceof TagBindings<?, ?> tags ? new Row<>(tags.pool) : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public static <T> Set<T> snapshot(Collection<T> values) {
        if (!(values instanceof Row<?> row)) return Set.copyOf(values);
        return ((Row<T>) row).snapshot();
    }

    // MappedRegistry finishes all additions before calling Holder.Reference.bindTags.
    private static final class Row<T> extends ArrayList<T> {
        private final Row<?>[] pool;
        private Set<T> frozen;

        Row(Row<?>[] pool) {
            super(2);
            this.pool = pool;
        }

        @SuppressWarnings("unchecked")
        Set<T> snapshot() {
            int size = size();
            if (size == 0) return Set.of();
            int hash = size;
            for (int i = 0; i < size; i++) hash = 31 * hash + System.identityHashCode(get(i));
            int slot = (hash ^ (hash >>> 16)) & (pool.length - 1);
            // Keep colliding variant families in the same bounded scratch array.
            // A full probe replaces only the home slot. No holder or tags survive a rebind here.
            for (int probe = 0; probe < 4; probe++) {
                int index = (slot + probe) & (pool.length - 1);
                var other = pool[index];
                if (other == null) {
                    slot = index;
                    break;
                }
                // Match references and input order, including duplicates. Preserve Set.copyOf's
                // chosen representative and iteration order even for equal but distinct keys.
                if (other.size() != size) continue;
                int i = 0;
                while (i < size && get(i) == other.get(i)) i++;
                if (i == size) return (Set<T>) other.frozen;
            }
            frozen = size == 1 ? Set.of(get(0)) : Set.copyOf(this);
            pool[slot] = this;
            return frozen;
        }
    }
}
