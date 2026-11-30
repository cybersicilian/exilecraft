package com.cybersicilian.exile.rules.hunt;

import java.util.HashMap;
import java.util.Map;

/**
 * One player's kills of each species, for hunt trophies (Terraria's banners, reshaped: #299). Every
 * {@link #EVERY}th kill of a species earns that species' trophy. Kills are their own count, apart from the
 * bestiary's studies: a sketch studies a creature but is not a kill. Species are entity type ids.
 */
public final class HuntTally {
    /** Kills of one species per trophy. */
    public static final int EVERY = 50;

    private final Map<String, Integer> kills = new HashMap<>();

    /** True when the {@code kills}th kill of a species earns a trophy: the 50th, the 100th, and so on. */
    public static boolean earnsTrophy(int kills) {
        return kills > 0 && kills % EVERY == 0;
    }

    /** Records one kill and returns the species' new count. */
    public int add(String species) {
        return kills.merge(species, 1, Integer::sum);
    }

    /** Records one kill and says whether it earns a trophy. */
    public boolean addAndEarns(String species) {
        return earnsTrophy(add(species));
    }

    public int count(String species) {
        return kills.getOrDefault(species, 0);
    }

    /** Kills still needed for the next trophy of a species (50 when it has none yet). */
    public int toNext(String species) {
        return EVERY - count(species) % EVERY;
    }

    /** A copy of every count, for saving. */
    public Map<String, Integer> counts() {
        return Map.copyOf(kills);
    }

    /** A tally from saved counts; counts below one are dropped. */
    public static HuntTally of(Map<String, Integer> saved) {
        HuntTally t = new HuntTally();
        saved.forEach((k, v) -> { if (v != null && v > 0) t.kills.put(k, v); });
        return t;
    }
}
