package com.cybersicilian.exile.rules.district;

import java.util.HashMap;
import java.util.Map;

/**
 * What a district gives while nobody is near (docs/plans/districts.md § 5, D10, #2452). Each loaded day its work is
 * tallied in its own units (trees felled, cells harvested, blocks dug, heads tended) and the goods they gave. A day it
 * spends unloaded yields at the last loaded day's rate, never more than its ground holds: a woodlot or a pit draws its
 * ground down (no tree grows back unseen), while a field or a pasture holds the same each day. Later this runs on the
 * simulation (docs/spacetime.md). No Minecraft types: goods are item ids.
 */
public final class DistrictYield {
    private DistrictYield() {}

    /** One district's tally. */
    public static final class Tally {
        /** Whether its ground holds the same each day (a field, a pasture) rather than running out (a woodlot, a pit). */
        public final boolean renews;
        long unitsToday;
        final Map<String, Long> madeToday = new HashMap<>();
        long rate;
        final Map<String, Long> perDay = new HashMap<>();
        long standing;

        public Tally(boolean renews) {
            this.renews = renews;
        }

        /** Work done today while loaded: {@code units} of it, giving these goods. */
        public void record(long units, Map<String, Long> made) {
            unitsToday += units;
            made.forEach((k, v) -> madeToday.merge(k, v, Long::sum));
        }

        /** What its ground holds now, as a loaded look at it counts it (grown trees, cells, blocks left to dig). */
        public void standing(long units) {
            standing = Math.max(0, units);
        }

        public long rate() { return rate; }

        /** The units worked so far today. */
        public long today() { return unitsToday; }

        public long left() { return standing; }

        /**
         * Ends a day. Loaded, the day's work becomes the rate (a day with none keeps the old rate) and nothing more is
         * given. Unloaded, the day's goods at the rate, scaled down to what the ground still holds, are returned.
         */
        public Map<String, Long> close(boolean loaded) {
            Map<String, Long> out = new HashMap<>();
            if (loaded) {
                if (unitsToday > 0) {
                    rate = unitsToday;
                    perDay.clear();
                    perDay.putAll(madeToday);
                }
            } else if (rate > 0) {
                long units = Math.min(rate, standing);
                if (!renews) standing -= units;
                for (Map.Entry<String, Long> e : perDay.entrySet()) {
                    long n = e.getValue() * units / rate;
                    if (n > 0) out.put(e.getKey(), n);
                }
            }
            unitsToday = 0;
            madeToday.clear();
            return out;
        }

        /** For the save: rate, standing, and the goods per day. */
        public long[] numbers() { return new long[] {rate, standing}; }

        public Map<String, Long> goods() { return Map.copyOf(perDay); }

        public void restore(long rate, long standing, Map<String, Long> goods) {
            this.rate = rate;
            this.standing = standing;
            perDay.clear();
            perDay.putAll(goods);
        }
    }
}
