package com.cybersicilian.exile.rules;

/**
 * Husbandry, first cut (#2357, Ian's card "trough first"; the genome, pens and shelter stay in #316). A cow or goat
 * gives milk, a hen lays and a sheep regrows wool only while it is fed: it ate (at a feeding trough or from a hand,
 * its breeding food) within the last {@link #FED_DAYS} days, counted on the overworld's day number as spoilage is.
 * Fed animals behave as vanilla. Numbers marked draft are first drafts (README rule 10), recorded in DESIGN-CALLS.
 */
public final class Husbandry {
    private Husbandry() {}

    /** The shortest coop stay is 200 ticks. An egg due during that stay belongs in the coop. */
    public static boolean coopVisit(boolean adult, boolean fed, boolean brooding, int ticksToEgg) {
        return adult && fed && !brooding && ticksToEgg >= 0 && ticksToEgg <= 200;
    }

    /** The last-fed day of an animal that has never eaten. */
    public static final long NEVER = Long.MIN_VALUE;

    /** Draft: days a meal keeps an animal fed; 1 means only the day it ate. */
    public static final long FED_DAYS = 1;

    /**
     * Whether an animal that last ate on {@code lastFedDay} is fed on {@code today}. A last-fed day after today (the
     * clock was set back) does not count: the animal has to eat again.
     */
    public static boolean fed(long lastFedDay, long today) { return fed(lastFedDay, today, FED_DAYS); }

    /** As {@link #fed(long, long)}, for a meal that keeps the animal fed {@code days} days (a stable's is longer). */
    public static boolean fed(long lastFedDay, long today, long days) {
        if (lastFedDay == NEVER || lastFedDay > today) return false;
        return today - lastFedDay < days;
    }

    /** The last-fed day after the animal eats on {@code today}: always today, even when the clock was set back. */
    public static long ate(long today) { return today; }
}
