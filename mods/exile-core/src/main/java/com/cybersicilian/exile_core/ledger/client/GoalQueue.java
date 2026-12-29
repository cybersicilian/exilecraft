package com.cybersicilian.exile_core.ledger.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The first goal is pinned. Promoting a goal never discards the previous one. */
final class GoalQueue<K> {
    private final List<K> goals = new ArrayList<>();

    private int revision;
    int revision() { return revision; }

    void pin(K id) { goals.remove(id); goals.addFirst(id); revision++; }
    void add(K id) { if (!goals.contains(id)) { goals.add(id); revision++; } }
    void remove(K id) { if (goals.remove(id)) revision++; }
    int index(K id) { return goals.indexOf(id); }
    int size() { return goals.size(); }
    K first() { return goals.isEmpty() ? null : goals.getFirst(); }
    List<K> list() { return List.copyOf(goals); }
    void clear() { goals.clear(); revision++; }
    void retire(Predicate<K> done) { if (goals.removeIf(done)) revision++; }
}
