package com.cybersicilian.exile_core.client.perf;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.Spliterator;
import java.util.stream.StreamSupport;

/** Snapshot a sized view at first traversal. Keep its encounter order for comparator ties. */
public final class SortedIterator<T> implements Iterator<T> {
    private Spliterator<T> source;
    private Comparator<? super T> order;
    private T[] values;
    private int index;

    public static <T> Iterator<T> sorted(Set<T> source, Comparator<? super T> order) {
        return new SortedIterator<>(source.spliterator(), Objects.requireNonNull(order));
    }

    private SortedIterator(Spliterator<T> source, Comparator<? super T> order) {
        this.source = source;
        this.order = order;
    }

    @SuppressWarnings("unchecked") // The private buffer only receives elements of source.
    private void prepare() {
        long size = source.getExactSizeIfKnown();
        if (size < 0 || size >= Integer.MAX_VALUE - 8) {
            values = (T[]) StreamSupport.stream(source, false).sorted(order).toArray();
        } else {
            // Accessories' filtered view implements toArray with an extra growable list.
            values = (T[]) new Object[(int) size];
            source.forEachRemaining(value -> values[index++] = value);
            // Accessories beta.54's filtered set can advertise slots it never yields.
            if (index < size) values = Arrays.copyOf(values, index);
            index = 0;
            Arrays.sort(values, order);
        }
        source = null;
        order = null;
    }

    @Override public boolean hasNext() {
        if (source != null) prepare();
        return index < values.length;
    }

    @Override public T next() {
        if (!hasNext()) throw new NoSuchElementException();
        T value = values[index];
        values[index++] = null;
        return value;
    }
}
