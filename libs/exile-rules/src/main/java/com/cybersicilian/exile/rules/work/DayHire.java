package com.cybersicilian.exile.rules.work;

import java.util.UUID;

/**
 * Hiring a townsperson for a day (#2508, after Millénaire's hired villagers): a guard of the town's watch or a
 * companion, either of whom walks and fights at your side (#2516), for one in-game day at a daily wage, extended a day at a time or let go early. A
 * member of the townsperson's own town pays half; the town's treasury covers the rest. Hired hands share one stance per
 * employer: aggressive (they go after enemies near them) or passive (they only answer what attacks you or them). Pure
 * rule, no Minecraft.
 */
public final class DayHire {
    /** Ticks in a hired day. */
    public static final long DAY = 24_000;
    /** Copper a day's hire costs at the least, before the price level: nobody walks into danger for a station wage of 1. */
    public static final double FLOOR = 20;
    /** A guard's wage over a companion's: both fight at your side (#2516), but a guard is the town's watch. */
    public static final double GUARD_RATE = 1.5;
    /** How far the stance call carries, in blocks. */
    public static final double STANCE_REACH = 16;
    /** How far a hand looks for enemies, sideways and up or down. */
    public static final double LOOK = 16, LOOK_UP = 8;
    /** Farther than this from their employer, a hand catches up at once rather than walking. */
    public static final double CATCH_UP = 24;

    private DayHire() {}

    /** Who is paying, until when, and whether their hands go looking for a fight. */
    public record Contract(UUID employer, long until, boolean aggressive) {
        public boolean over(long now) {
            return now > until;
        }

        /** Whole hours (1,000 ticks) left, never below zero. */
        public int hoursLeft(long now) {
            return (int) Math.max(0, (until - now) / 1000);
        }

        public Contract extended() {
            return new Contract(employer, until + DAY, aggressive);
        }

        public Contract stance(boolean aggressive) {
            return new Contract(employer, until, aggressive);
        }
    }

    /** A new day's contract from {@code now}, passive until told otherwise. */
    public static Contract hire(UUID employer, long now) {
        return new Contract(employer, now + DAY, false);
    }

    /** A hand's full day wage: their trade's day or the floor at this price level, whichever is more; guards more. */
    public static long wage(long tradeWage, double priceLevel, boolean guard) {
        double base = Math.max(tradeWage, FLOOR * Math.max(0, priceLevel));
        return Math.max(Wages.MIN, Math.round(base * (guard ? GUARD_RATE : 1)));
    }

    /** What the hiring player pays: half for a member of the hand's own town, else all of it. */
    public static long playerShare(long wage, boolean member) {
        return member ? Math.max(Wages.MIN, wage / 2) : wage;
    }

    /** Can {@code employer} hire, extend or release this hand now: free, or already theirs. */
    public static boolean free(Contract current, UUID employer, long now) {
        return current == null || current.over(now) || current.employer().equals(employer);
    }
}
