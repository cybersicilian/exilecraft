package com.cybersicilian.exile.rules;

/**
 * Being rested (DESIGN-CALLS: Sleep and fatigue, #772/#854): the home half of the XP multiplier counts only while you
 * slept a night in your own bed within the last two nights. Days are Minecraft days ({@code dayTime / 24000}); a
 * night slept is stamped with the morning it ends on. A Vigil draught active on a day counts as that day's night, so
 * it holds off one missed night. No meter and no new penalty: unrested, the home half falls back to neutral.
 */
public final class Rest {
    private Rest() {}

    /** No night recorded yet (a new save); callers stamp "today" on first sight, so nobody starts unrested. */
    public static final long UNKNOWN = Long.MIN_VALUE;
    /** Nights you can miss before the bonus goes: on the second missed morning you are unrested. */
    public static final int RESTED_NIGHTS = 2;
    public static final long TICKS_PER_DAY = 24_000L;

    /** The day a {@code dayTime} falls on (day 0 starts at the first sunrise). */
    public static long day(long dayTime) { return Math.floorDiv(dayTime, TICKS_PER_DAY); }

    /** Whether a player whose last rest was on {@code lastRestDay} is still rested on {@code today}. */
    public static boolean rested(long lastRestDay, long today) {
        return lastRestDay != UNKNOWN && today - lastRestDay < RESTED_NIGHTS;
    }

    /** The last rest day after resting on {@code day} (a night at home, or a Vigil draught); never moves back. */
    public static long restOn(long lastRestDay, long day) {
        return lastRestDay == UNKNOWN ? day : Math.max(lastRestDay, day);
    }

    /** The home multiplier as it counts: the house's own while rested, else {@link XpMultiplier#NEUTRAL}. */
    public static double homeMultiplier(double home, boolean rested) {
        return rested ? home : XpMultiplier.NEUTRAL;
    }
}
