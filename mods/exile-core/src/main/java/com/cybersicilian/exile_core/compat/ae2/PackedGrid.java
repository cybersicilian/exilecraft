package com.cybersicilian.exile_core.compat.ae2;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.ToIntFunction;

/** Stable, row-major packing. Null cells are holes. Split repeated items at their actual stack limit. */
final class PackedGrid<T> {
    record Slot<T>(T key, int count, int firstCell) {}

    private final int[] slots;
    private final List<Slot<T>> bill;

    PackedGrid(List<T> cells, int capacity, ToIntFunction<T> limit) {
        var indices = new LinkedHashMap<T, Integer>();
        var stacks = new ArrayList<Slot<T>>();
        slots = new int[cells.size()];
        for (int i = 0; i < slots.length; i++) {
            T key = cells.get(i);
            if (key == null) {
                slots[i] = -1;
                continue;
            }
            Integer index = indices.get(key);
            if (index == null || stacks.get(index).count() >= limit.applyAsInt(key)) {
                if (stacks.size() >= capacity) throw new IllegalArgumentException("Too many input stacks");
                index = stacks.size();
                indices.put(key, index);
                stacks.add(new Slot<>(key, 1, i));
            } else {
                var prev = stacks.get(index);
                stacks.set(index, new Slot<>(key, prev.count() + 1, prev.firstCell()));
            }
            slots[i] = index;
        }
        if (stacks.isEmpty()) throw new IllegalArgumentException("Empty grid");
        bill = List.copyOf(stacks);
    }

    List<Slot<T>> bill() { return bill; }
    int slot(int cell) { return slots[cell]; }

    boolean matches(int index, T key, long count) {
        return index >= 0 && index < bill.size() && bill.get(index).count() == count && bill.get(index).key().equals(key);
    }
}
