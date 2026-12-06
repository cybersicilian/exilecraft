package com.cybersicilian.exile.rules;

/**
 * Spoilage that never breaks stacking (design bible: Calories and cuisine, food spoils). A food stack carries one
 * whole number, its batch day: the in-game day it was made, pushed later by cold storage. Items from the same
 * batch stack. Stacking two batches always succeeds and keeps the older batch day, so merging costs a little
 * freshness, never a slot. Storage adjusts the batch day in whole days when a stack leaves it, so stacks that went
 * in together come out together.
 */
public final class Spoilage {
    public enum Stage {
        FRESH(1.0), GOOD(0.85), STALE(0.6), SPOILING(0.3), ROTTEN(0.0);

        private final double quality;

        Stage(double quality) { this.quality = quality; }

        /** The share of a food's nutrients a meal at this stage gives (the stomach's quality argument). */
        public double quality() { return quality; }
    }

    /** How fast food ages where it is kept: 1.0 in a warm room, less when cold. */
    public enum Storage {
        HOT(1.5), WARM(1.0), CELLAR(0.5), ICEBOX(0.25), COLD_ROOM(0.1), SEALED(0.0);

        private final double rate;

        Storage(double rate) { this.rate = rate; }

        public double rate() { return rate; }
    }

    /**
     * What the food sits in, on top of the room (By hand tab: crocks and storage jars are the first containers that
     * slow spoilage). A lidded crock keeps better than a jar; an open shelf or basket changes nothing. A sealed jar
     * (beeswax) is {@link Storage#SEALED}, a room-independent stop.
     */
    public enum Container {
        OPEN(1.0), STORAGE_JAR(0.75), CROCK(0.5);

        private final double factor;

        Container(double factor) { this.factor = factor; }

        public double factor() { return factor; }
    }

    /** The ageing rate of food in a container in a room: the two multiply. */
    public static double rate(Storage room, Container container) { return room.rate() * container.factor(); }

    /**
     * A food's shelf life at a warm room's rate: Fresh until {@code freshDays}, Rotten at {@code rotDays}, the days
     * between split evenly into Good, Stale and Spoiling. A food that never rots (bread) stops at Stale. A shelf with
     * no fresh days never spoils (grain, salt, honey, canned goods).
     */
    public record Shelf(double freshDays, double rotDays, boolean rots) {
        public static final Shelf NEVER = new Shelf(0, 0, false);

        /** The old one-number form: rotten at {@code rotDays}, fresh for the first quarter of that. */
        public static Shelf ofRotDays(double rotDays) {
            return rotDays <= 0 ? NEVER : new Shelf(rotDays / 4.0, rotDays, true);
        }

        public boolean neverSpoils() { return freshDays <= 0 && rotDays <= 0; }

        /** As {@link #leaveStorage(long, long, Storage)}, at an explicit rate (perks such as Root Cellar change it). */
    public static long leaveStorage(long batchDay, long daysStored, double rate) {
        if (rate > 1.0) return batchDay - (long) Math.floor(daysStored * (rate - 1.0));
        return batchDay + (long) Math.floor(daysStored * (1.0 - Math.max(0, rate)));
    }

    /** Preserving multiplies the days a food lasts (salting x3, smoking or drying x4, pickling x6). */
        public Shelf times(double factor) {
            if (neverSpoils()) return this;
            if (Double.isInfinite(factor)) return NEVER;
            return new Shelf(freshDays * factor, rotDays * factor, rots);
        }
    }

    /** Base shelf life by food group (food tab: Preservation and storage), at a warm room's rate. */
    public enum FoodGroup {
        RAW_FISH(1, 3, true), RAW_MEAT(2, 5, true), FRUIT(3, 8, true), COOKED(3, 8, true),
        ROOT(6, 20, true), BREAD(4, 12, false), PRESERVED(15, 60, true), NEVER(0, 0, false);

        private final Shelf shelf;

        FoodGroup(double freshDays, double rotDays, boolean rots) { this.shelf = new Shelf(freshDays, rotDays, rots); }

        public Shelf shelf() { return shelf; }

        public static java.util.Optional<FoodGroup> byId(String id) {
            try {
                return java.util.Optional.of(valueOf(id.trim().toUpperCase(java.util.Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                return java.util.Optional.empty();
            }
        }
    }

    /** Preserving (Design tab: salting x3, smoking or drying x4, pickling x6; canning stops spoilage). */
    public enum Preservation {
        NONE(1), SALTED(3), SMOKED(4), DRIED(4), PICKLED(6), CANNED(Double.POSITIVE_INFINITY);

        private final double factor;

        Preservation(double factor) { this.factor = factor; }

        public double factor() { return factor; }

        public Shelf apply(Shelf shelf) { return shelf.times(factor); }
    }

    private Spoilage() {}

    /** The stage of a food {@code ageDays} old on this shelf. */
    public static Stage stage(double ageDays, Shelf shelf) {
        if (shelf.neverSpoils() || ageDays < shelf.freshDays()) return Stage.FRESH;
        Stage s;
        if (ageDays >= shelf.rotDays()) {
            s = Stage.ROTTEN;
        } else {
            double third = (shelf.rotDays() - shelf.freshDays()) / 3.0;
            double past = ageDays - shelf.freshDays();
            s = past < third ? Stage.GOOD : past < 2 * third ? Stage.STALE : Stage.SPOILING;
        }
        if (!shelf.rots() && s.ordinal() > Stage.STALE.ordinal()) return Stage.STALE;
        return s;
    }

    /**
     * How many days old a food is in the middle of {@code stage} on this shelf: what loot found long after it was
     * packed is aged by ({@code exile_core:spoil}). Fresh is 0; Rotten is the rot day. A food that never rots can't
     * get past Stale, and one that never spoils stays Fresh, so both answer what they can reach.
     */
    public static double ageAt(Stage stage, Shelf shelf) {
        if (shelf.neverSpoils() || stage == Stage.FRESH) return 0;
        Stage reach = !shelf.rots() && stage.ordinal() > Stage.STALE.ordinal() ? Stage.STALE : stage;
        if (reach == Stage.ROTTEN) return shelf.rotDays();
        double third = (shelf.rotDays() - shelf.freshDays()) / 3.0;
        return shelf.freshDays() + third * (reach.ordinal() - Stage.GOOD.ordinal() + 0.5);
    }

    /** The stage of a stack with batch day {@code batchDay} on day {@code today}. */
    public static Stage stage(long batchDay, long today, Shelf shelf) {
        return stage((double) Math.max(0, today - batchDay), shelf);
    }

    /** The stage after {@code ageDays} for a food that is rotten at {@code spoilDays}; 0 means it never spoils. */
    public static Stage stage(long ageDays, double spoilDays) {
        if (spoilDays <= 0 || ageDays <= 0) return Stage.FRESH;
        double f = ageDays / spoilDays;
        if (f < 0.25) return Stage.FRESH;
        if (f < 0.5) return Stage.GOOD;
        if (f < 0.75) return Stage.STALE;
        if (f < 1.0) return Stage.SPOILING;
        return Stage.ROTTEN;
    }

    /** The batch day of a merged stack: the older one, so stacking never refuses. */
    public static long merge(long batchDayA, long batchDayB) { return Math.min(batchDayA, batchDayB); }

    /**
     * The batch day of two batches of a food fluid poured together (#1051): the volume-weighted average, so a tank
     * never refuses to mix. Kept as a fraction so a trickle of fresh fluid moves a big tank's day a little each time;
     * the bowl or bottle filled from it takes the whole day below ({@link #pouredDay}).
     */
    public static double mix(double dayA, long amountA, double dayB, long amountB) {
        long total = Math.max(0, amountA) + Math.max(0, amountB);
        if (total == 0) return Math.min(dayA, dayB);
        return (dayA * Math.max(0, amountA) + dayB * Math.max(0, amountB)) / total;
    }

    /** The batch day a vessel filled from a mixed fluid takes: the whole day at or before the average. */
    public static long pouredDay(double day) { return (long) Math.floor(day); }

    /**
     * A mixed fluid's grade or cook level as a vessel filled from it takes it (#1051): batches average these by
     * volume, as they do the day ({@link #mix}), and the vessel takes the nearest whole level.
     */
    public static int pouredLevel(double level) { return (int) Math.round(level); }

    /**
     * The batch day of a food fluid kept {@code daysKept} days in a room that ages food at {@code rate} (#1051): as
     * {@link #leaveStorage(long, long, double)}, but kept as a fraction so a tank can settle it every day without
     * rounding the cold away. A cellar (0.5) moves it half a day later per day kept; a hot room (1.5) half a day
     * earlier.
     */
    public static double kept(double batchDay, long daysKept, double rate) {
        return batchDay + Math.max(0, daysKept) * (1.0 - Math.max(0, rate));
    }

    /**
     * The batch day of a stack leaving storage: it aged only {@code rate} of the days it spent there, so the batch
     * day moves later by the rest, rounded down to whole days.
     */
    public static long leaveStorage(long batchDay, long daysStored, Storage storage) {
        if (storage.rate() > 1.0) {
            return batchDay - (long) Math.floor(daysStored * (storage.rate() - 1.0)); // heat ages it faster
        }
        return batchDay + (long) Math.floor(daysStored * (1.0 - storage.rate()));
    }

    /** As {@link #leaveStorage(long, long, Storage)}, at an explicit rate (perks such as Root Cellar change it). */
    public static long leaveStorage(long batchDay, long daysStored, double rate) {
        if (rate > 1.0) return batchDay - (long) Math.floor(daysStored * (rate - 1.0));
        return batchDay + (long) Math.floor(daysStored * (1.0 - Math.max(0, rate)));
    }

    /** Preserving multiplies the days a food lasts: salting x3, smoking or drying x4, pickling x6; canning seals. */
    public static double preserved(double spoilDays, double factor) { return spoilDays * factor; }
}
