package com.cybersicilian.exile.rules.resist;

import java.util.EnumMap;
import java.util.Map;

/**
 * Pips of each resistance, from {@link #MIN} (weak to it) to {@link #MAX}; none is left out. Pieces add up, and the
 * sum is held to that range, so a fourth pip is spare and may cancel a weakness.
 */
public record Resists(Map<Resist, Integer> pips) {
    public static final int MIN = -3, MAX = 3;
    public static final Resists NONE = new Resists(Map.of());
    /** The share of the harm that lands at MIN to MAX pips. */
    private static final double[] LANDS = {2, 1.75, 1.5, 1, 1 / 2.0, 1 / 3.0, 1 / 5.0};
    /** A set's pieces, the ones that carry its pips first. */
    public enum Part { CHEST, LEGS, HEAD, FEET }

    public Resists {
        EnumMap<Resist, Integer> kept = new EnumMap<>(Resist.class);
        pips.forEach((r, n) -> { if (n != 0) kept.put(r, n); });
        pips = Map.copyOf(kept);
    }

    public int get(Resist r) { return Math.max(MIN, Math.min(MAX, pips.getOrDefault(r, 0))); }

    public boolean isEmpty() { return pips.isEmpty(); }

    public Resists plus(Resists o) {
        if (o.isEmpty()) return this;
        if (isEmpty()) return o;
        EnumMap<Resist, Integer> sum = new EnumMap<>(Resist.class);
        sum.putAll(pips);
        o.pips.forEach((r, n) -> sum.merge(r, n, Integer::sum));
        return new Resists(sum);
    }

    /**
     * One piece's share of a set whose whole is these pips: a pip a piece, on the largest pieces first, so a set of
     * three is one on the chest, legs and head, and the whole set never gives more than its pips.
     */
    public Resists piece(Part part) {
        EnumMap<Resist, Integer> out = new EnumMap<>(Resist.class);
        pips.forEach((r, n) -> { if (part.ordinal() < Math.abs(n)) out.put(r, Integer.signum(n)); });
        return new Resists(out);
    }

    /** The share of a harm that lands through this many pips. */
    public static double lands(int pips) { return LANDS[Math.max(MIN, Math.min(MAX, pips)) - MIN]; }

    /** Pips as a card writes them: "++", "−", or nothing. */
    public static String marks(int pips) { return (pips < 0 ? "−" : "+").repeat(Math.min(MAX, Math.abs(pips))); }
}
