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
 * ordinals so null is a normal key. Subclasses may also append
 * keys with a separate membership index. Growth rehashes only the flat entries.
 * No links, tombstones or removal API. Intended for large sets (4,096 keys per page).
 */
public class AppendOnlySet<E> extends AbstractSet<E> {
    private static final int SHIFT = 12;
    private static final int PAGE = 1 << SHIFT;
    private static final float LOAD = 0.75f;
    private Object[][] pages;
    private int[] slots;
    private int size, indexed, limit;

    public AppendOnlySet(int expected) {
        int capacity = HashCommon.arraySize(expected, LOAD);
        slots = new int[capacity];
        limit = HashCommon.maxFill(capacity, LOAD);
        pages = new Object[(capacity + PAGE - 1) >>> SHIFT][];
    }

    @SuppressWarnings("unchecked")
    protected final E at(int index) {
        return (E) pages[index >>> SHIFT][index & (PAGE - 1)];
    }

    private int find(Object key, int hash) {
        int mask = slots.length - 1;
        int pos = hash & mask;
        for (int entry; (entry = slots[pos]) != 0; pos = (pos + 1) & mask) {
            if (Objects.equals(key, at(entry - 1))) break;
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
        if (indexed == limit) {
            int capacity = HashCommon.arraySize(indexed + 1, LOAD);
            int[] previous = slots;
            slots = new int[capacity];
            limit = HashCommon.maxFill(capacity, LOAD);
            for (int entry : previous) {
                if (entry == 0) continue;
                var existing = at(entry - 1);
                int mixed = HashCommon.mix(Objects.hashCode(existing));
                slots[find(existing, mixed)] = entry;
            }
            pos = find(key, hash);
        }
        append(key);
        slots[pos] = size;
        indexed++;
        return true;
    }

    /** For subclasses that index some keys independently. */
    protected final void append(E key) {
        int page = size >>> SHIFT;
        if (page == pages.length) pages = Arrays.copyOf(pages, page * 2);
        if ((size & (PAGE - 1)) == 0) pages[page] = new Object[PAGE];
        pages[page][size & (PAGE - 1)] = key;
        size++;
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
