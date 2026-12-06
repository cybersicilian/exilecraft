package com.cybersicilian.exile.rules.economy;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BiConsumer;

/**
 * What one person, or a whole town, goes through in a day: for each good, how many units and how badly
 * (docs/economy.md § Appetites). Pure: goods are plain ids ({@code "drink"}, {@code "fuel"}), no Minecraft types.
 * Immutable; {@link #plus} and {@link #scaled} make new ones.
 */
public final class Appetite {
    /** How badly a good is wanted: a need is bought at nearly any price and hurts when short; a want is not. */
    public enum Kind { NEED, WANT }

    /** Units a day of one good and how badly they are wanted. */
    public record Portion(double perDay, Kind kind) {
        public Portion {
            Objects.requireNonNull(kind);
            if (!(perDay >= 0) || !Double.isFinite(perDay)) throw new IllegalArgumentException("perDay " + perDay);
        }

        /** Two portions of one good: the units add, and a need outranks a want. */
        Portion plus(Portion o) {
            return new Portion(perDay + o.perDay, kind == Kind.NEED || o.kind == Kind.NEED ? Kind.NEED : Kind.WANT);
        }
    }

    public static final Appetite NONE = new Appetite(Map.of());

    private final Map<String, Portion> portions;

    public Appetite(Map<String, Portion> portions) {
        this.portions = Collections.unmodifiableMap(new TreeMap<>(portions));
    }

    /** The portion of {@code good}, or null when it is not wanted at all. */
    public Portion get(String good) {
        return portions.get(good);
    }

    /** Units a day of {@code good}; 0 when not wanted. */
    public double perDay(String good) {
        Portion p = portions.get(good);
        return p == null ? 0 : p.perDay();
    }

    public Map<String, Portion> portions() {
        return portions;
    }

    public boolean isEmpty() {
        return portions.isEmpty();
    }

    public void forEach(BiConsumer<String, Portion> action) {
        portions.forEach(action);
    }

    /** Both appetites together, good by good. */
    public Appetite plus(Appetite other) {
        if (other.isEmpty()) return this;
        if (isEmpty()) return other;
        Map<String, Portion> sum = new TreeMap<>(portions);
        other.portions.forEach((good, p) -> sum.merge(good, p, Portion::plus));
        return new Appetite(sum);
    }

    /** Every portion times {@code factor} (a child eats half). */
    public Appetite scaled(double factor) {
        if (factor == 1) return this;
        if (!(factor >= 0)) throw new IllegalArgumentException("factor " + factor);
        Map<String, Portion> out = new TreeMap<>();
        portions.forEach((good, p) -> out.put(good, new Portion(p.perDay() * factor, p.kind())));
        return new Appetite(out);
    }

    @Override public boolean equals(Object o) {
        return o instanceof Appetite a && a.portions.equals(portions);
    }

    @Override public int hashCode() {
        return portions.hashCode();
    }

    @Override public String toString() {
        return "Appetite" + portions;
    }
}
