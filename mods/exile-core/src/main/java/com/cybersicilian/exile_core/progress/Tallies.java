package com.cybersicilian.exile_core.progress;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;

/**
 * A player's counts toward counted progression criteria, keyed by trigger and match ({@code hint|place|#c:seeds}),
 * so criteria that count the same events share one tally. Kept through death.
 */
public final class Tallies {
    public static final Codec<Tallies> CODEC =
            Codec.unboundedMap(Codec.STRING, Codec.INT).xmap(m -> new Tallies(new HashMap<>(m)), t -> t.counts);

    private final Map<String, Integer> counts;

    public Tallies() { this(new HashMap<>()); }

    private Tallies(Map<String, Integer> counts) { this.counts = counts; }

    public int get(String key) { return counts.getOrDefault(key, 0); }

    /** Adds {@code amount} and returns the new count. */
    public int add(String key, int amount) { return counts.merge(key, amount, Integer::sum); }
}
