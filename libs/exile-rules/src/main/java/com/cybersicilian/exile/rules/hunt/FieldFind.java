package com.cybersicilian.exile.rules.hunt;

import java.util.List;
import java.util.Optional;

/**
 * A chance to exchange one ordinary unit of a real drop. Widespread species cap salvage at the spawn band's
 * act as well as the hunter's. A regional specialist can have a fixed minimum instead. Omit a missing provider
 * by keeping the original drop, even when a lower tier was available.
 */
public record FieldFind<T>(T from, boolean scaled, List<Tier<T>> finds) {
    public static final double CHANCE = 0.25;
    public record Tier<T>(int act, T item) {}

    public FieldFind {
        finds = List.copyOf(finds);
        if (finds.isEmpty()) throw new IllegalArgumentException("Missing finds");
        int previous = -1;
        for (var tier : finds) {
            if (tier.act() <= previous || tier.act() > 10 || from.equals(tier.item())) {
                throw new IllegalArgumentException("Unordered or redundant find " + tier);
            }
            previous = tier.act();
        }
    }

    /** A negative band means the creature has no level. */
    public Optional<T> pick(int hunter, int band, double roll) {
        if (!(roll >= 0 && roll < CHANCE)) return Optional.empty();
        int limit = scaled ? Math.min(hunter, band) : hunter;
        for (int i = finds.size() - 1; i >= 0; i--) {
            Tier<T> tier = finds.get(i);
            if (tier.act() <= limit) return Optional.of(tier.item());
        }
        return Optional.empty();
    }
}
