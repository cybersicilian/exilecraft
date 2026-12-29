package com.cybersicilian.exile_commons.town;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.RandomAccess;

/** Mutable census. AbstractList routes iterator, sublist and bulk writes through these same three operations. */
final class Roster<T> extends AbstractList<T> implements RandomAccess {
    private final ArrayList<T> rows = new ArrayList<>();
    Runnable invalidate = () -> {};

    @Override public int size() { return rows.size(); }
    @Override public T get(int i) { return rows.get(i); }

    @Override public T set(int i, T value) {
        T previous = rows.set(i, value);
        invalidate.run();
        return previous;
    }

    @Override public void add(int i, T value) {
        rows.add(i, value);
        modCount++;
        invalidate.run();
    }

    @Override public T remove(int i) {
        T previous = rows.remove(i);
        modCount++;
        invalidate.run();
        return previous;
    }
}
