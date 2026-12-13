package com.cybersicilian.exile.rules.crime;

/**
 * Forgery's numbers (docs/progression/skills-niche-6.md § Forgery, #1501). A forged paper is made out to one town and
 * shown to its guard at a stop. Whether the guard takes it is one roll ({@link #chance}); what a taken paper does
 * depends on the hand that made it ({@link #worksAs}): a pass turns the watch away for a day, and from Forged Pardon
 * (70) a paper against light heat clears it outright. A paper the guard sees through is fraud.
 */
public final class ForgeryRules {
    /** Steady Hand: forged papers pass a quick look. */
    public static final int STEADY_HAND = 20;
    /** Forged Pardon: a forged paper clears heat of severity {@link #PARDON_SEVERITY} or less. */
    public static final int FORGED_PARDON = 70;
    /** The gravest heat a forged pardon clears (the doc's "a mark of severity 2 or less"). */
    public static final int PARDON_SEVERITY = 2;
    /** What a paper seen through weighs as fraud, in copper, a step of severity. */
    public static final long FRAUD_WORTH = 100;
    private static final double BASE = 0.30, SKILL = 0.35, STEADY = 0.15, GRAVE = 0.07;

    /** What a paper the guard takes does. */
    public enum Use { PASS, PARDON }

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
