package com.cybersicilian.exile_core.client.perf;

import it.unimi.dsi.fastutil.HashCommon;
import java.util.AbstractSet;
import java.util.Arrays;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;

/**
 * Insertion-ordered keys for a single writer followed by read-only publication.
 * Pages preserve original objects and make scans sequential. Buckets store one-based
 * ordinals so null is a normal key. Since occupancy never reaches capacity,
 * spare high bits can reject most collisions before dereferencing a key.
 * No links, tombstones or removal API. Intended for large sets (4,096 keys per page).
 */
public final class AppendOnlySet<E> extends AbstractSet<E> {
    private static final int SHIFT = 12;
    private static final int PAGE = 1 << SHIFT;
    private static final float LOAD = 0.75f;
    private Object[][] pages;
    private int[] slots;
    private int size, limit;

    public AppendOnlySet(int expected) {
        int capacity = HashCommon.arraySize(expected, LOAD);
        slots = new int[capacity];
        limit = HashCommon.maxFill(capacity, LOAD);
        pages = new Object[(capacity + PAGE - 1) >>> SHIFT][];
    }

    @SuppressWarnings("unchecked")
    private E at(int index) {
        return (E) pages[index >>> SHIFT][index & (PAGE - 1)];
    }

    private int find(Object key, int hash) {
        int mask = slots.length - 1;
        int pos = hash & mask;
        for (int entry; (entry = slots[pos]) != 0; pos = (pos + 1) & mask) {
            if (((entry ^ hash) & ~mask) == 0 && Objects.equals(key, at((entry & mask) - 1))) break;
        }
        return pos;
    }

    @Override public int size() { return size; }
    @Override public boolean contains(Object key) {
        return slots[find(key, HashCommon.mix(Objects.hashCode(key)))] != 0;
    }

    @Override public boolean add(E key) {
        int hash = HashCommon.mix(Objects.hashCode(key));
        int pos = find(key, hash);
        if (slots[pos] != 0) return false;
        if (size == limit) {
            int capacity = HashCommon.arraySize(size + 1, LOAD);
            slots = new int[capacity];
            limit = HashCommon.maxFill(capacity, LOAD);
            int length = (capacity + PAGE - 1) >>> SHIFT;
            if (length > pages.length) pages = Arrays.copyOf(pages, length);
            for (int i = 0; i < size; i++) {
                var existing = at(i);
                int mixed = HashCommon.mix(Objects.hashCode(existing));
                slots[find(existing, mixed)] = (mixed & -capacity) | (i + 1);
            }
            pos = find(key, hash);
        }
        int page = size >>> SHIFT;
        if ((size & (PAGE - 1)) == 0) pages[page] = new Object[PAGE];
        pages[page][size & (PAGE - 1)] = key;
        slots[pos] = (hash & -slots.length) | ++size;
        return true;
    }

    @Override public Iterator<E> iterator() {
        return new Iterator<>() {
            private int next;
            @Override public boolean hasNext() { return next < size; }
            @Override public E next() {
                if (!hasNext()) throw new NoSuchElementException();
                return at(next++);
            }
        };
    }

    @Override public Spliterator<E> spliterator() {
        return Spliterators.spliterator(this, Spliterator.ORDERED | Spliterator.DISTINCT);
    }

    @Override public void forEach(Consumer<? super E> action) {
        Objects.requireNonNull(action);
        for (int i = 0; i < size; i++) action.accept(at(i));
    }
}
