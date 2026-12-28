package com.cybersicilian.exile_core.client.perf;

import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.stream.Stream;

/**
 * A finite sorted stream has to buffer every element before returning the first.
 * Request its final array on first traversal, avoiding a second growable buffer
 * in the JDK stream iterator. Only use when full materialization is required.
 */
public final class SortedIterator<T> implements Iterator<T> {
    private Stream<T> source;
    private Object[] values;
    private int index;

    public SortedIterator(Stream<T> source) {
        this.source = source;
    }

    @Override public boolean hasNext() {
        if (source != null) {
            values = source.toArray();
            source = null;
        }
        return index < values.length;
    }

    @SuppressWarnings("unchecked")
    @Override public T next() {
        if (!hasNext()) throw new NoSuchElementException();
        T value = (T) values[index];
        values[index++] = null;
        return value;
    }
}
