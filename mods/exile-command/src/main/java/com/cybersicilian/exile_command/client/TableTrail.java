package com.cybersicilian.exile_command.client;

import java.util.ArrayDeque;
import java.util.EnumMap;

/** Only links between tasks create return steps. Choosing a tab never creates a trail through every tab. */
final class TableTrail<T extends Enum<T>> {
    private final EnumMap<T, Integer> first;
    private final ArrayDeque<T> trail = new ArrayDeque<>();

    TableTrail(Class<T> type) {
        first = new EnumMap<>(type);
    }

    void remember(T page, int scroll) { first.put(page, Math.max(0, scroll)); }
    int position(T page) { return first.getOrDefault(page, 0); }
    void clear() { trail.clear(); }
    T previous() { return trail.peek(); }
    T back() { return trail.poll(); }

    void link(T page, T next) {
        if (page == next) return;
        if (!trail.contains(next)) trail.push(page);
        else while (trail.pop() != next) { /* Unwind the loop. */ }
    }
}
