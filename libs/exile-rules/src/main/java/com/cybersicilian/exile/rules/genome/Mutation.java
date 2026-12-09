package com.cybersicilian.exile.rules.genome;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * A species mutation (#54): two parent species, crossed while every condition holds, may yield a new species. The
 * Ledger's Breeding page lists each mutation with its conditions met or unmet; a mutation shows only once both
 * parents have been seen ({@link #visible}). Tries follow {@link MutationLuck}, so bad luck has a floor.
 * Parents are an unordered pair. Conditions are opaque ids the caller decides (biome, climate band, block nearby).
 */
public record Mutation(String parentA, String parentB, String child, double chance, List<String> conditions) {
    public Mutation {
        conditions = List.copyOf(conditions);
        MutationLuck.worstCase(chance); // validates the chance
    }

    public boolean matches(String a, String b) {
        return (parentA.equals(a) && parentB.equals(b)) || (parentA.equals(b) && parentB.equals(a));
    }

    /** Conditions not in {@code met}: what the Breeding page shows as unmet. */
    public List<String> unmet(Set<String> met) {
        return conditions.stream().filter(c -> !met.contains(c)).toList();
    }

    /** Shown once the player has seen both parents. */
    public boolean visible(Set<String> seenSpecies) {
        return seenSpecies.contains(parentA) && seenSpecies.contains(parentB);
    }

    /** One try after {@code failures} earlier misses: the child, or empty when a condition fails or the roll misses. */
    public Optional<String> attempt(Set<String> met, int failures, RandomGenerator random) {
        if (!unmet(met).isEmpty()) return Optional.empty();
        return random.nextDouble() < MutationLuck.chance(chance, failures) ? Optional.of(child) : Optional.empty();
    }
}
