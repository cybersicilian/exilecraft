package com.cybersicilian.exile.rules.calendar;

/**
 * Random Starfall nights (#3276, docs/calendar.md): besides the feast's certain one on the 7th of Reaping, about one
 * night a month is a Starfall night once the Tolling Ring has fallen. The roll is a pure function of the world's seed
 * and the calendar day, so it needs no saved state, the server and any tool agree on it, and {@code /time add} across a
 * few weeks shows the same nights every time.
 */
public final class StarfallNights {
    /** One night in this many is a Starfall night: one a month of fourteen days, on average. */
    public static final int ONE_IN = 14;

    private StarfallNights() {
    }

    /** Whether calendar day {@code day} of the world with {@code seed} rolls a random Starfall night. */
    public static boolean rolled(long seed, long day) {
        return Long.remainderUnsigned(mix(seed ^ mix(day + 0x5f4a_11L)), ONE_IN) == 0;
    }

    /** SplitMix64's finaliser: spreads neighbouring days and seeds across the whole range. */
    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }
}
