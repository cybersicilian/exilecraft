package com.cybersicilian.exile.rules.world;

/**
 * Land contamination (#2524, docs/plans/hbm-port.md § 2.2): a level per chunk, in units a Geiger counter reads, that
 * decays by half-life, is scraped off with the topsoil, washes out under rain or a sprinkler, or is waited out.
 * Decay is lazy: a chunk keeps its level and the time it was last written, and a read works the decay out from the
 * time since, so unloaded land decays while nobody plays and nothing ticks. Draft numbers (rule 10).
 */
public final class Contamination {
    private Contamination() {}

    /** Game ticks in an in-game day. */
    public static final double TICKS_PER_DAY = 24000;
    /** Below this a chunk counts as clean and is dropped from the record. */
    public static final double FLOOR = 0.01;
    /** Surface columns in a chunk: each is scraped once. */
    public static final int COLUMNS = 256;
    /** The share of a chunk's level that scraping every column's topsoil takes ("most of the level"). */
    public static final double SCRAPED_WHOLE = 0.8;
    /** In-game days of rain (or sprinkling) that halve a chunk's level. */
    public static final double WASH_HALF_LIFE_DAYS = 2;
    /** The most bands an exposure source counts: past it, the dose stops rising. */
    public static final int MAX_BANDS = 500;

    /** How long a kind of contamination lasts: short-lived fallout, or a meltdown's or a spill's long-lived isotopes. */
    public enum Kind {
        FALLOUT("fallout", 8),
        SPILL("spill", 40);

        private final String id;
        private final double halfLifeDays;

        Kind(String id, double halfLifeDays) {
            this.id = id;
            this.halfLifeDays = halfLifeDays;
        }

        public String id() { return id; }

        public double halfLifeDays() { return halfLifeDays; }

        /** The kind named {@code id}, or {@link #SPILL} (the long-lived, cautious reading) for an unknown name. */
        public static Kind byId(String id) {
            for (Kind k : values()) if (k.id.equals(id)) return k;
            return SPILL;
        }
    }

    /** {@code level} after {@code days} of decay at {@code halfLifeDays}; never more than it was. */
    public static double decayed(double level, double days, double halfLifeDays) {
        if (level <= 0) return 0;
        if (days <= 0 || halfLifeDays <= 0) return level;
        return level * Math.pow(0.5, days / halfLifeDays);
    }

    /** {@link #decayed} over game ticks, for {@code kind}. */
    public static double decayedTicks(double level, long ticks, Kind kind) {
        return decayed(level, ticks / TICKS_PER_DAY, kind.halfLifeDays());
    }

    /**
     * The share of a chunk's current level one column's topsoil takes, so that scraping all {@link #COLUMNS} takes
     * {@link #SCRAPED_WHOLE}: {@code 1 - (1 - whole)^(1 / columns)}.
     */
    public static double scrapeShare() {
        return 1 - Math.pow(1 - SCRAPED_WHOLE, 1.0 / COLUMNS);
    }

    /** The factor left after {@code seconds} of rain or sprinkling ({@link #WASH_HALF_LIFE_DAYS}; a day is 1,200 s). */
    public static double washFactor(double seconds) {
        if (seconds <= 0) return 1;
        return Math.pow(0.5, seconds / (WASH_HALF_LIFE_DAYS * TICKS_PER_DAY / 20));
    }

    /**
     * How many times over a source with a line of {@code perBand} doses at {@code level}: 0 below the line, then one
     * band for each {@code perBand}, up to {@link #MAX_BANDS}.
     */
    public static int bands(double level, double perBand) {
        if (perBand <= 0 || level < perBand) return 0;
        return (int) Math.min(MAX_BANDS, Math.floor(level / perBand));
    }
}
