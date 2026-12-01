package com.cybersicilian.exile.rules.work;

/**
 * A station worker's daily wage and its payday (docs/station-work.md, #690). The wage is what their trade would earn
 * them in a day at their level: {@code output x levelFactor x (product price - input cost)}, at least one copper. A
 * worker is paid once a day; a day they aren't paid they don't work, and after {@link #QUIT_AFTER} unpaid days in a
 * row they quit.
 */
public final class Wages {
    /** The least anyone works for, in copper. */
    public static final long MIN = 1;
    /** Unpaid days in a row before a worker quits (a default, not Ian's call). */
    public static final int QUIT_AFTER = 3;

    private Wages() {}

    /** What a day of a trade is worth, in copper: its output at their level times the margin on each unit. */
    public static double dayValue(double output, double levelFactor, double productPrice, double inputCost) {
        return output * levelFactor * (productPrice - inputCost);
    }

    /** The daily wage for a day's worth: rounded, and never less than {@link #MIN}. */
    public static long daily(double dayValue) {
        return Math.max(MIN, Math.round(dayValue));
    }

    /**
     * A squad soldier's daily wage (Exile Command, #1049): the station wage their trade would earn them, at a
     * soldier's {@code rate} (a config value; 1 pays a day at their trade), never less than {@link #MIN}.
     */
    public static long soldier(long stationWage, double rate) {
        return Math.max(MIN, Math.round(stationWage * Math.max(0, rate)));
    }

    /** What a payday came to. */
    public enum Outcome {
        /** Paid for today (now, or earlier today). */
        PAID,
        /** Not paid today: no work until the wage is there. */
        UNPAID,
        /** The last of {@link #QUIT_AFTER} unpaid days: they leave the job. */
        QUIT
    }

    /**
     * A worker's pay so far: the last day they were paid, the last day a payday failed, and how many days in a row it
     * has failed. A new hire starts with {@link #hired}.
     */
    public record Account(long paidDay, long missedDay, int unpaidStreak) {
        /** Hired on {@code day}: nothing paid yet, nothing missed. */
        public static Account hired(long day) {
            return new Account(day - 1, day - 1, 0);
        }

        public boolean paidOn(long day) {
            return paidDay >= day;
        }

        /**
         * Payday on {@code day}, where {@code paying} says whether the wage was there to take. Once paid, the day
         * stays paid. A failed payday counts toward quitting once a day, however often it is tried that day.
         */
        public Settled settle(long day, boolean paying) {
            if (paidOn(day)) return new Settled(this, Outcome.PAID, false);
            if (paying) return new Settled(new Account(day, missedDay, 0), Outcome.PAID, false);
            if (missedDay >= day) return new Settled(this, unpaidStreak >= QUIT_AFTER ? Outcome.QUIT : Outcome.UNPAID, false);
            Account next = new Account(paidDay, day, unpaidStreak + 1);
            return new Settled(next, next.unpaidStreak >= QUIT_AFTER ? Outcome.QUIT : Outcome.UNPAID, true);
        }
    }

    /** The account after a payday, its outcome, and whether this was the day's first miss (for the cue). */
    public record Settled(Account account, Outcome outcome, boolean newMiss) {}
}
