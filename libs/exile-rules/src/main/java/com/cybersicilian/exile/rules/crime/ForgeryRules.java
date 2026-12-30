package com.cybersicilian.exile.rules.crime;

/**
 * Forgery's numbers (docs/progression/skills-niche-6.md § Forgery, #1501). A forged paper is made out to one town and
 * shown to its guard at a stop. Whether the guard takes it is one roll ({@link #chance}); what a taken paper does
 * depends on the hand that made it ({@link #worksAs}): a pass turns the watch away for a day, and from Forged Pardon
 * (70) a paper against light heat clears it outright. A paper the guard sees through is fraud.
 *
 * <p>The other papers are the same sheet with something more on it ({@link Marks}): a pressed seal (Seal Copy, 45)
 * and aged ink make it likelier to be taken; a confession (Pin It on Them) clears heat however grave, the mark moved
 * to "a stranger"; a hand of Letters Patent (99) makes a title's writ, which clears any heat and turns the watch away
 * for a season. A toll writ (Trade Writ) is shown at a toll post instead of beads ({@link #writChance}).
 */
public final class ForgeryRules {
    /** Steady Hand: forged papers pass a quick look. */
    public static final int STEADY_HAND = 20;
    /** Forged Pardon: a forged paper clears heat of severity {@link #PARDON_SEVERITY} or less. */
    public static final int FORGED_PARDON = 70;
    /** The gravest heat a forged pardon clears (the doc's "a mark of severity 2 or less"). */
    public static final int PARDON_SEVERITY = 2;
    /** What a paper seen through weighs as fraud, in garnets, a step of severity. */
    public static final long FRAUD_WORTH = 100;
    private static final double BASE = 0.30, SKILL = 0.35, STEADY = 0.15, GRAVE = 0.07;

    /** Seal Copy: a wax copy of a seal pressed on the paper. */
    public static final int SEAL_COPY = 45;
    /** Letters Patent: a title's writ. */
    public static final int LETTERS_PATENT = 99;
    /** How long a town's watch looks away from the bearer of a taken writ of title: a season of three 14-day months. */
    public static final long PATENT_TICKS = 42L * 24000L;
    private static final double SEAL = 0.10, AGED = 0.05;

    /** What a paper the guard takes does. */
    public enum Use { PASS, PARDON, PATENT }

    /**
     * What is on a forged paper besides the hand that made it.
     *
     * @param sealed     a wax copy of a seal is pressed on it (Seal Copy)
     * @param aged       its ink looks years old (Aged Ink)
     * @param confession it is a confession in a stranger's name (Pin It on Them)
     * @param masterwork it can't be told from the real thing
     */
    public record Marks(boolean sealed, boolean aged, boolean confession, boolean masterwork) {
        public static final Marks NONE = new Marks(false, false, false, false);
    }

    private ForgeryRules() {}

    /**
     * The chance a guard takes a forged paper.
     *
     * @param hand       the Forgery level of the hand that made it, 0 to 99
     * @param bonus      the maker's {@code forgery.chance_forgery_passes}, 0 to 1
     * @param severity   how grave the heat is, 1 to 5 ({@link WatchRules#severity})
     * @param masterwork made with Masterwork: it can't be told from the real thing
     */
    public static double chance(int hand, double bonus, int severity, boolean masterwork) {
        if (masterwork) return 1;
        int h = Math.max(0, Math.min(99, hand));
        double p = BASE + h / 99.0 * SKILL + (h >= STEADY_HAND ? STEADY : 0) + Math.max(0, Math.min(1, bonus))
                - (Math.max(1, Math.min(5, severity)) - 1) * GRAVE;
        return Math.max(0.05, Math.min(0.95, p));
    }

    /** As {@link #chance(int, double, int, boolean)}, with what else is on the paper: a seal and aged ink each help. */
    public static double chance(int hand, double bonus, int severity, Marks marks) {
        if (marks.masterwork()) return 1;
        double p = chance(hand, bonus, severity, false) + (marks.sealed() ? SEAL : 0) + (marks.aged() ? AGED : 0);
        return Math.max(0.05, Math.min(0.95, p));
    }

    /** The chance a toll keeper takes a forged toll writ: a quick look, as the lightest heat. */
    public static double writChance(int hand, double bonus, Marks marks) {
        return chance(hand, bonus, 1, marks);
    }

    /** What a toll writ seen through weighs as {@link CrimeKind#FRAUD}: the toll it tried to skip, at least a step. */
    public static long writFraud(long toll) {
        return Math.max(FRAUD_WORTH, toll);
    }

    /**
     * What a taken paper does, with what is on it: a writ of title (a hand of {@link #LETTERS_PATENT}) clears any heat
     * and turns the watch away for a season; a confession clears any heat; else as {@link #worksAs(int, int)}.
     */
    public static Use worksAs(int hand, int severity, Marks marks) {
        if (hand >= LETTERS_PATENT) return Use.PATENT;
        return marks.confession() ? Use.PARDON : worksAs(hand, severity);
    }

    /** What a paper made at Forgery {@code hand} does against heat of {@code severity} once the guard takes it. */
    public static Use worksAs(int hand, int severity) {
        return hand >= FORGED_PARDON && severity <= PARDON_SEVERITY ? Use.PARDON : Use.PASS;
    }

    /** The act's level for forging against heat of {@code severity}: graver heat is the harder paper, 1 to 5. */
    public static int trainLevel(int severity) {
        return Math.max(1, Math.min(5, severity));
    }

    /** What a paper seen through weighs as {@link CrimeKind#FRAUD}, in copper. */
    public static long fraudWorth(int severity) {
        return FRAUD_WORTH * Math.max(1, Math.min(5, severity));
    }
}
