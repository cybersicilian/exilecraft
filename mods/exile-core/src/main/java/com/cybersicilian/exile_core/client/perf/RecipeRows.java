package com.cybersicilian.exile_core.client.perf;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Inline the first entry in JEI's private indexes. Promote in original insertion order,
 * with the original fastutil capacities, so collision and traversal order survive growth. */
public final class RecipeRows {
    private RecipeRows() {}

    public static final class Row<K, V> extends AbstractMap<K, V> {
        private Map<K, V> table;
        private final Supplier<Map<K, V>> factory;
        private K key;
        private V value;
        private boolean present;

        public Row(Supplier<Map<K, V>> factory) {
            this.factory = factory;
        }

        private Map<K, V> table() {
            if (table == null) {
                table = factory.get();
                if (present) table.put(key, value);
                key = null;
                value = null;
                present = false;
            }
            return table;
        }

        @Override public int size() {
            return table != null ? table.size() : present ? 1 : 0;
        }

        @Override public boolean containsKey(Object candidate) {
            return table != null ? table.containsKey(candidate) : present && Objects.equals(candidate, key);
        }

        @Override public V get(Object candidate) {
            return getOrDefault(candidate, null);
        }

        @Override public V getOrDefault(Object candidate, V fallback) {
            if (table != null) return table.getOrDefault(candidate, fallback);
            return present && Objects.equals(candidate, key) ? value : fallback;
        }

        @Override public V computeIfAbsent(K candidate, Function<? super K, ? extends V> mapping) {
            // HashMap inserts collisions differently in computeIfAbsent and put.
            if (table != null || present && !Objects.equals(candidate, key))
                return table().computeIfAbsent(candidate, mapping);
            return super.computeIfAbsent(candidate, mapping);
        }

        @Override public V put(K candidate, V next) {
            if (table != null || present && !Objects.equals(candidate, key)) return table().put(candidate, next);
            if (!present) {
                key = candidate;
                present = true;
            }
            V previous = value;
            value = next;
            return previous;
        }

        @Override public void forEach(BiConsumer<? super K, ? super V> action) {
            Objects.requireNonNull(action);
            if (table != null) table.forEach(action);
            else if (present) action.accept(key, value);
        }

        @Override public Set<Entry<K, V>> entrySet() {
            return table().entrySet();
        }
    }

    public static final class Categories<E> extends AbstractSet<E> {
        private ObjectOpenHashSet<E> table;
        private E first;
        private boolean present;

        private ObjectOpenHashSet<E> table() {
            if (table == null) {
                table = new ObjectOpenHashSet<>(2);
                if (present) table.add(first);
                first = null;
                present = false;
            }
            return table;
        }

        @Override public boolean add(E value) {
            if (table != null) return table.add(value);
            if (present) return !Objects.equals(value, first) && table().add(value);
            first = value;
            present = true;
            return true;
        }

        @Override public int size() {
            return table != null ? table.size() : present ? 1 : 0;
        }

        @Override public boolean contains(Object value) {
            return table != null ? table.contains(value) : present && Objects.equals(value, first);
        }

        @Override public Stream<E> stream() {
            if (table != null) return table.stream();
            return present ? Stream.of(first) : Stream.empty();
        }

        @Override public Iterator<E> iterator() {
            return table().iterator();
        }
    }
}
