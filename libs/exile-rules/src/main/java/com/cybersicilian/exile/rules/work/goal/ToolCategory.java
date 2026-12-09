package com.cybersicilian.exile.rules.work.goal;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Predicate;

/**
 * A ranked list of what counts as one kind of work tool (#2508), read from {@code data/<ns>/work_tools/*.json}, after
 * Millénaire's tool categories: each entry is an item id or {@code #tag} with a rank, and a worker takes the best
 * ranked tool the toolbox holds. Entries name pack items and tags only (no vanilla gear in the pack).
 *
 * <p>The pack's tools are Tinkers tools, one item for every material, so an entry alone can't tell a flint hand axe
 * from a cobalt one. {@link #tiers} ranks them by what they are made of (#2517): probe blocks, weakest gate first
 * (an item id or a {@code #tag}, whose first block stands for it); a tool's tier is one past the last probe it is the
 * right tool for, so a pick that takes diamond ore but not obsidian is iron tier. Between tools of one tier the better
 * ranked entry wins, then the faster on the first probe ({@link Score}).
 */
public record ToolCategory(String id, List<Entry> entries, List<String> tiers) {
    public record Entry(String match, int rank) {}

    /**
     * How good one tool is for this category: its tier first (by {@link #tiers}), then its entry rank, then its speed
     * on the first probe ({@link #speedProbe}). Higher is better.
     */
    public record Score(int tier, int rank, float speed) implements Comparable<Score> {
        public static final Comparator<Score> ORDER = Comparator.comparingInt(Score::tier).thenComparingInt(Score::rank)
                .thenComparingDouble(Score::speed);

        @Override
        public int compareTo(Score o) {
            return ORDER.compare(this, o);
        }
    }

    public ToolCategory {
        entries = List.copyOf(entries);
        tiers = List.copyOf(tiers);
    }

    public ToolCategory(String id, List<Entry> entries) {
        this(id, entries, List.of());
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

    /**
     * A tool's tier: one past the last of {@link #tiers} it is the right tool for ({@code rightFor} tests a probe), 0
     * when it is right for none or the category has no probes.
     */
    public int tier(Predicate<String> rightFor) {
        for (int i = tiers.size() - 1; i >= 0; i--) if (rightFor.test(tiers.get(i))) return i + 1;
        return 0;
    }

    /**
     * The probe a tool's speed is read on: the weakest the category names, which every tool of the kind is right for
     * (so the speed is the material's, not a wrong tool's); empty without probes.
     */
    public Optional<String> speedProbe() {
        return tiers.isEmpty() ? Optional.empty() : Optional.of(tiers.get(0));
    }
}
