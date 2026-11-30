package com.cybersicilian.exile_scp.mutation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

/**
 * Picks the mutation a specimen takes where it spawns. Pure: the caller says which biome and structure entries the
 * spawn point matches, so this runs the same in a unit test and in the world.
 */
public final class MutationPicker {
    private MutationPicker() {}

    /**
     * The mutation for a specimen spawning at a place, or null for the plain form.
     *
     * @param all        every loaded mutation
     * @param specimen   the specimen's entity id
     * @param inBiome    true for a biome entry (an id or a {@code #tag}) the spawn point's biome matches
     * @param inStructure true for a structure id whose piece contains the spawn point
     * @param onGround   true for a block entry (an id or a {@code #tag}) the specimen stands on or clings to
     * @param roll       a number in [0, 1) choosing among several matches by weight
     */
    public static Mutation pick(Collection<Mutation> all, String specimen, Predicate<String> inBiome,
                                Predicate<String> inStructure, Predicate<String> onGround, double roll) {
        List<Mutation> matches = new ArrayList<>();
        int total = 0;
        for (Mutation m : all) {
            if (!m.fits(specimen)) continue;
            if (m.biomes().stream().anyMatch(inBiome) || m.structures().stream().anyMatch(inStructure)
                    || m.ground().stream().anyMatch(onGround)) {
                matches.add(m);
                total += m.weight();
            }
        }
        if (matches.isEmpty()) return null;
        double at = Math.max(0, Math.min(roll, 0.999999)) * total;
        for (Mutation m : matches) {
            at -= m.weight();
            if (at < 0) return m;
        }
        return matches.get(matches.size() - 1);
    }

    /** {@link #pick} for a place with no ground entries to test. */
    public static Mutation pick(Collection<Mutation> all, String specimen, Predicate<String> inBiome,
                                Predicate<String> inStructure, double roll) {
        return pick(all, specimen, inBiome, inStructure, g -> false, roll);
    }
}
