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

    /** A chunk level at or past which what grows or grazes there carries a load and its livestock sicken (#2767). */
    public static final double FOOD_LINE = 1.0;
    /** The share of its chunk's level each food item harvested or butchered there carries. */
    public static final double FOOD_SHARE = 0.05;
    /** Radiation exposure for each unit of load eaten (an exposure of 1 sets the sickness in). */
    public static final double EATEN_DOSE = 0.1;
    /** The chunk level at which its livestock stop breeding altogether. */
    public static final double BARREN_LEVEL = 100;
    /** In-game days a grazing animal takes to come halfway to its land's food load (#2798). */
    public static final double GRAZE_HALF_DAYS = 0.5;
    /** In-game days an animal off hot land takes to clear half its load (#2798). */
    public static final double CLEAR_HALF_DAYS = 4;
    /**
     * In-game days of extra clearing a feeding of clean fodder is worth, counted only for time since the last one
     * (#2814): an animal fed clean once a day clears twice as fast, and feeding it more often adds nothing.
     */
    public static final double FED_CLEAR_DAYS = 1;
    /** The share of its parents' average body load a newborn carries (#2814). */
    public static final double INHERIT_SHARE = 0.5;
    /** Blocks a held Geiger counter reaches to read the animal it is pointed at (#2817). */
    public static final double PROBE_REACH = 4;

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

    /** What one food item grown or grazed on a chunk at {@code level} carries: {@link #FOOD_SHARE} of it, to the hundredth; 0 under {@link #FOOD_LINE}. */
    public static double foodLoad(double level) {
        if (level < FOOD_LINE) return 0;
        return Math.round(level * FOOD_SHARE * 100) / 100.0;
    }

    /** The radiation exposure from eating one item carrying {@code load}; nothing worn cuts it. */
    public static double eatenDose(double load) {
        return load <= 0 ? 0 : load * EATEN_DOSE;
    }

    /** The slowness amplifier for livestock on a chunk at {@code level}: -1 (none) under the line, 0 from 1, 1 from 10, 2 from 100. */
    public static int livestockSlowness(double level) {
        if (level < FOOD_LINE) return -1;
        return (int) Math.min(2, Math.floor(Math.log10(level)));
    }

    /** The chance a pairing of livestock on a chunk at {@code level} fails: 0 under the line, rising to 1 at {@link #BARREN_LEVEL}. */
    public static double barren(double level) {
        if (level < FOOD_LINE) return 0;
        return Math.min(1, level / BARREN_LEVEL);
    }

    /** An animal's body load {@code dose} after {@code days} off hot land: it halves every {@link #CLEAR_HALF_DAYS}; clean under {@link #FLOOR}. */
    public static double cleared(double dose, double days) {
        double left = decayed(dose, days, CLEAR_HALF_DAYS);
        return left < FLOOR ? 0 : left;
    }

    /**
     * An animal's body load after grazing (#2798): {@code dose} as it was, {@code offDays} since then away from hot land
     * ({@link #cleared}), then {@code onDays} on a chunk at {@code level}, where it comes toward that land's
     * {@link #foodLoad} by {@link #GRAZE_HALF_DAYS} and never past it. Bounded: a load over the land's clears toward it.
     */
    public static double grazed(double dose, double offDays, double onDays, double level) {
        double d = cleared(Math.max(0, dose), Math.max(0, offDays));
        double ceiling = foodLoad(level);
        if (onDays <= 0) return d;
        if (d >= ceiling) return Math.max(ceiling, cleared(d, onDays));
        return ceiling - (ceiling - d) * Math.pow(0.5, onDays / GRAZE_HALF_DAYS);
    }

    /**
     * An animal's body load {@code dose} after one feeding (#2814), {@code sinceFedDays} after its last: clean fodder
     * ({@code feedLoad} under {@link #FLOOR}) clears {@link #FED_CLEAR_DAYS} more, but no more than the time since the
     * last feeding, so it doubles the clearing rate at most; loaded fodder clears nothing and brings the body up to its
     * own load.
     */
    public static double fed(double dose, double sinceFedDays, double feedLoad) {
        double d = Math.max(0, dose);
        if (feedLoad >= FLOOR) return Math.max(d, feedLoad);
        return cleared(d, Math.min(FED_CLEAR_DAYS, Math.max(0, sinceFedDays)));
    }

    /** A newborn's body load from parents carrying {@code a} and {@code b} (#2814): {@link #INHERIT_SHARE} of their average; clean under {@link #FLOOR}. */
    public static double inherited(double a, double b) {
        double load = (Math.max(0, a) + Math.max(0, b)) / 2 * INHERIT_SHARE;
        return load < FLOOR ? 0 : load;
    }

    /**
     * What each of {@code count} items carries when {@code total} is pooled over them: the share, to the hundredth; 0
     * (clean) under {@link #FLOOR}.
     */
    public static double pooled(double total, int count) {
        if (count <= 0 || total <= 0) return 0;
        double each = Math.round(total / count * 100) / 100.0;
        return each < FLOOR ? 0 : each;
    }

    /**
     * Whether pooling {@code total} over {@code count} items keeps it (#2817): a clean pool does, and a loaded one does
     * while each item still carries at least {@link #FLOOR}. A merge that would round a hot item away into clean ones is
     * refused, so the load never vanishes.
     */
    public static boolean poolKeeps(double total, int count) {
        return total <= 0 || pooled(total, count) > 0;
    }

    /**
     * What each of {@code count} items carries when a station pools {@code total} over a batch it has already made or
     * merged (#2822): the {@link #pooled} share, but never under {@link #FLOOR} while the batch took a hot input (at
     * least {@link #FLOOR} in all). A station cannot refuse a merge as a stack can ({@link #poolKeeps}), so the load is
     * kept at the floor instead: clean food can't launder a hot item away.
     */
    public static double batchShare(double total, int count) {
        double each = pooled(total, count);
        return each > 0 || count <= 0 || total < FLOOR ? each : FLOOR;
    }

    /**
     * An animal's body load read as land (#2817): the chunk level whose food carries {@code load}, the inverse of
     * {@link #foodLoad}, so a Geiger counter pointed at a cow reads the same figure as the land it grazed.
     */
    public static double bodyUnits(double load) {
        return load <= 0 ? 0 : load / FOOD_SHARE;
    }
}
