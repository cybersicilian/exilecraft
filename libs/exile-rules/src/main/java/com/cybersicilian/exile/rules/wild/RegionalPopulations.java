package com.cybersicilian.exile.rules.wild;

import com.cybersicilian.exile.rules.RoomClimate;
import java.util.Locale;

/**
 * Regional wild animal populations (#3341): each 8 by 8 chunk region (the same region grid aquifers use) holds a
 * carrying capacity of each wild animal species. Kills thin the local population, lowering natural spawn weight until
 * the species is hunted out ({@link Abundance#GONE}) and stops spawning nearby. Over each day, depleted populations
 * regrow according to the region's outdoor climate ({@link RoomClimate.Outdoor}): mild, wet regions recover fastest,
 * while cold, freezing, hot or dry regions recover slowly.
 *
 * <p>Pure: no Minecraft classes.
 */
public final class RegionalPopulations {
    /** Chunk shift per region: 2^3 = 8 by 8 chunks (128 by 128 blocks), matching {@code AquiferData.REGION_SHIFT}. */
    public static final int REGION_SHIFT = 3;
    /** Default carrying capacity of one wild animal species in an untouched region. */
    public static final double DEFAULT_CAPACITY = 16.0;
    /** Base animals regrown per day in an ideal mild, damp climate. */
    public static final double BASE_DAILY_REGROWTH = 1.0;
    /** Slowdown while recolonizing from below 1 (hunted out: strays must wander in from neighbouring regions). */
    public static final double RECOLONIZE_FACTOR = 0.5;
    /** Ratio thresholds separating {@link Abundance} bands. */
    public static final double PLENTY_RATIO = 0.70;
    public static final double SCARCE_RATIO = 0.30;

    private RegionalPopulations() {}

    /** Local abundance as a word for the Bestiary and naturalists. */
    public enum Abundance {
        PLENTY, THINNING, SCARCE, GONE;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        /** The word for {@code count} out of {@code capacity}. Below 1 is hunted out ({@link #GONE}). */
        public static Abundance of(double count, double capacity) {
            if (count < 1.0 || capacity <= 0.0) return GONE;
            double ratio = count / capacity;
            if (ratio >= PLENTY_RATIO) return PLENTY;
            if (ratio <= SCARCE_RATIO) return SCARCE;
            return THINNING;
        }

        public static Abundance byId(String id) {
            if (id == null) return PLENTY;
            for (Abundance a : values()) if (a.id().equalsIgnoreCase(id.trim())) return a;
            return PLENTY;
        }
    }

    /** Region coordinate for a chunk coordinate. */
    public static int regionCoord(int chunkCoord) { return chunkCoord >> REGION_SHIFT; }

    /** Population left after {@code kills} wild kills in the region. */
    public static double afterKills(double current, int kills) {
        if (kills <= 0) return Math.max(0.0, current);
        return Math.max(0.0, current - kills);
    }

    /**
     * Natural spawn weight in {@code [0, 1]} for a species at {@code count} out of {@code capacity}.
     * Below 1 the species is hunted out and stops spawning ({@code 0}); at capacity it spawns at full rate ({@code 1}).
     */
    public static double spawnWeight(double count, double capacity) {
        if (count < 1.0 || capacity <= 0.0) return 0.0;
        return Math.min(1.0, count / capacity);
    }

    /** Whether a natural spawn roll in {@code [0, 1)} succeeds at this population level. */
    public static boolean allowsSpawn(double count, double capacity, double roll) {
        double weight = spawnWeight(count, capacity);
        return weight > 0.0 && roll < weight;
    }

    /** Warmth multiplier on daily regrowth: mild/warm climates are richest, freezing and scorching slowest. */
    public static double warmthFactor(double tempC) {
        return switch (RoomClimate.Warmth.of(tempC)) {
            case FREEZING -> 0.25;
            case COLD -> 0.45;
            case COOL -> 0.85;
            case WARM -> 1.0;
            case HOT -> 0.55;
        };
    }

    /** Wetness multiplier on daily regrowth: damp climates recover fastest, dry ones slowest. */
    public static double wetnessFactor(double humidity) {
        return switch (RoomClimate.Wetness.of(humidity)) {
            case DRY -> 0.35;
            case NORMAL -> 0.80;
            case DAMP -> 1.0;
        };
    }

    /** Animals regrown per day in {@code climate} when breeding stock ({@code count >= 1}) remains. */
    public static double dailyRegrowth(RoomClimate.Outdoor climate) {
        if (climate == null) return BASE_DAILY_REGROWTH * 0.8;
        return BASE_DAILY_REGROWTH * warmthFactor(climate.tempC()) * wetnessFactor(climate.humidity());
    }

    /**
     * Population after {@code days} of climate-driven regrowth. While below 1 (hunted out), recovery advances at
     * {@link #RECOLONIZE_FACTOR} of the daily rate as strays filter back in from neighbouring regions.
     */
    public static double regrow(double current, double capacity, RoomClimate.Outdoor climate, long days) {
        double cap = Math.max(0.0, capacity);
        double c = Math.max(0.0, Math.min(cap, current));
        if (days <= 0 || c >= cap) return c;
        double rate = dailyRegrowth(climate);
        if (rate <= 0.0) return c;
        double remaining = days;
        if (c < 1.0) {
            double slow = rate * RECOLONIZE_FACTOR;
            double need = (1.0 - c) / slow;
            if (remaining <= need) return Math.min(cap, c + remaining * slow);
            c = 1.0;
            remaining -= need;
        }
        return Math.min(cap, c + remaining * rate);
    }
}
