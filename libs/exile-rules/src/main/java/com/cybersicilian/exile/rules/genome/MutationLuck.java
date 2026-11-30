package com.cybersicilian.exile.rules.genome;

/**
 * Bad luck has a floor (#54, design rule 4): each failed try at a mutation raises the next try's chance by the base
 * chance, so a mutation shown at 10% arrives by the tenth try at the latest. Pure; the caller keeps the failure count.
 */
public final class MutationLuck {
    private MutationLuck() {}

    /** The chance of the next try after {@code failures} misses: {@code base * (failures + 1)}, at most 1. */
    public static double chance(double base, int failures) {
        if (!(base > 0) || base > 1) throw new IllegalArgumentException("base chance must be in (0, 1]");
        return Math.min(1, base * (Math.max(0, failures) + 1));
    }

    /** The most tries a mutation of {@code base} chance can take. */
    public static int worstCase(double base) {
        if (!(base > 0) || base > 1) throw new IllegalArgumentException("base chance must be in (0, 1]");
        return (int) Math.ceil(1 / base - 1e-9);
    }
}
