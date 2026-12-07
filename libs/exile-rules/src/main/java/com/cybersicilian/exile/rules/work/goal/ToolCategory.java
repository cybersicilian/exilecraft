package com.cybersicilian.exile.rules.work.goal;

import java.util.List;
import java.util.OptionalInt;
import java.util.function.Predicate;

/**
 * A ranked list of what counts as one kind of work tool (#2508), read from {@code data/<ns>/work_tools/*.json}, after
 * Millénaire's tool categories: each entry is an item id or {@code #tag} with a rank, and a worker takes the best
 * ranked tool the toolbox holds. Entries name pack items and tags only (no vanilla gear in the pack).
 */
public record ToolCategory(String id, List<Entry> entries) {
    public record Entry(String match, int rank) {}

    public ToolCategory {
        entries = List.copyOf(entries);
    }

    /** The best rank among the entries {@code matches} accepts; empty when the item is no tool of this kind. */
    public OptionalInt rank(Predicate<String> matches) {
        return entries.stream().filter(e -> matches.test(e.match())).mapToInt(Entry::rank).max();
    }

    /** The ranks to look for, best first, without repeats. */
    public int[] ranksBestFirst() {
        return entries.stream().mapToInt(Entry::rank).distinct().boxed().sorted((a, b) -> b - a).mapToInt(Integer::intValue).toArray();
    }

    /** The entries of exactly {@code rank}. */
    public List<Entry> at(int rank) {
        return entries.stream().filter(e -> e.rank() == rank).toList();
    }
}
