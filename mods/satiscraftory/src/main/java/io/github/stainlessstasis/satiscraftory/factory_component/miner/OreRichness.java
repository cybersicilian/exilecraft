package io.github.stainlessstasis.satiscraftory.factory_component.miner;

import java.util.Map;

/**
 * What a miner's ground scan is worth (pure rules, no Minecraft types). A miner counts the ore blocks of each kind
 * ({@code #c:ores/<kind>}) in its column; the commonest kind is what it mines, and the count of that kind sets its
 * pace: {@link #ORE_PER_ITEM_PER_MINUTE} ore blocks give one item a minute, up to {@link #MAX_ITEMS_PER_MINUTE}
 * (Satisfactory's Mk1 miner on a pure node). Ordinary ground is a trickle; a deposit, found far out under its surface
 * tell, is a mine. Below {@link #MIN_ORE} blocks the ground is too lean and the miner stands idle.
 */
public final class OreRichness {
    // Non-count results for the local survey, independent of the chunk map.
    public static final int PRESENCE_ONLY = -1;
    public static final int CLAIMED = -2;
    public static final int UNLOADED = -3;
    public static final int ORE_PER_ITEM_PER_MINUTE = 3;
    public static final int MAX_ITEMS_PER_MINUTE = 120;
    public static final int MIN_ORE = 6;
    private static final int TICKS_PER_MINUTE = 1200;

    /** The commonest kind and its count; {@code kind} is null when the scan found no ore. */
    public record Dominant(String kind, int count) {}

    private OreRichness() {}

    /** The kind with the most blocks; ties go to the kind first in name order, so a scan always picks the same. */
    public static Dominant dominant(Map<String, Integer> counts) {
        String best = null;
        int most = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            int n = e.getValue();
            if (n > most || (n == most && n > 0 && best != null && e.getKey().compareTo(best) < 0)) {
                best = e.getKey();
                most = n;
            }
        }
        return new Dominant(best, most);
    }

    public static boolean minable(int ore) {
        return ore >= MIN_ORE;
    }

    public static double itemsPerMinute(int ore) {
        return minable(ore) ? Math.min(MAX_ITEMS_PER_MINUTE, (double) ore / ORE_PER_ITEM_PER_MINUTE) : 0;
    }

    /** The pace as a share of the cap (0..1): how far a sample window's needle and the placement dial swing. */
    public static double rateShare(int ore) {
        return itemsPerMinute(ore) / MAX_ITEMS_PER_MINUTE;
    }

    /** Ticks between items, at least 1; 0 for ground too lean to mine. */
    public static long intervalTicks(int ore) {
        double perMinute = itemsPerMinute(ore);
        return perMinute <= 0 ? 0 : Math.max(1, Math.round(TICKS_PER_MINUTE / perMinute));
    }
}
