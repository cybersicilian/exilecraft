package com.cybersicilian.exile.rules.genome;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * One variant of a gene (#54). Of an organism's two alleles for a gene, the one with the higher {@code dominance}
 * shows; on a tie, the one listed first in the {@link Gene} shows. A showing allele's {@code stats} multiply the
 * organism's stats (yield, growth, ...; 1 when absent) and its {@code traits} are things it can do (frost_hardy, ...).
 */
public record Allele(String id, int dominance, Map<String, Double> stats, Set<String> traits) {
    public Allele {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) throw new IllegalArgumentException("allele id is blank");
        stats = Map.copyOf(stats);
        traits = Set.copyOf(traits);
        for (Map.Entry<String, Double> e : stats.entrySet()) {
            double v = e.getValue();
            if (!Double.isFinite(v) || v < 0) throw new IllegalArgumentException("allele " + id + ": stat " + e.getKey() + " must be finite and >= 0");
        }
    }

    /** An allele with no effect of its own (the wild type of most genes). */
    public static Allele plain(String id, int dominance) {
        return new Allele(id, dominance, Map.of(), Set.of());
    }

    /** This allele's multiplier on {@code stat}, 1 when it has none. */
    public double stat(String stat) {
        return stats.getOrDefault(stat, 1.0);
    }
}
