package com.cybersicilian.exile.rules.crime;

/**
 * Tax Evasion's numbers beyond the toll post (docs/progression/skills-niche-6.md § Tax Evasion, #1501): a vassal's
 * tithe that falls short of what its seat owed on the world turn, and a border crossed off the road with taxable
 * cargo. Both train the skill by what was dodged, and both are {@link CrimeKind#FRAUD} when someone sees.
 */
public final class TaxRules {
    /** Copper dodged per level of the act, and the most levels one dodge is worth. */
    public static final long COPPER_PER_LEVEL = 100;
    public static final int MAX_LEVEL = 8;
    /** Ticks after a toll post has judged a crossing during which the border itself asks nothing more. */
    public static final long CLEAR_TICKS = 600;
    /** Ticks a border crossing waits for a post to judge it before the border does. */
    public static final long WAIT_TICKS = 200;

    /** Charitable Foundation: each copper given from an account on the keeping town's books counts this many against a toll. */
    public static final long GIFT_WORTH = 2;

    /** A toll met partly by a gift: what leaves the traveller's account for the town's treasury, and what the purse still owes. */
    public record Gift(long given, long owed) {}

    private TaxRules() {}

    /** What a seat owed its liege for a season: its income at the tithe's rate. */
    public static long titheDue(long incomeCopper, int ratePermille) {
        return Math.max(0, incomeCopper) * Math.max(0, ratePermille) / 1000;
    }

    /** How far a tithe fell short of what was owed; nothing when it was paid in full. */
    public static long shortfall(long incomeCopper, int ratePermille, long paidCopper) {
        return Math.max(0, titheDue(incomeCopper, ratePermille) - Math.max(0, paidCopper));
    }

    /**
     * Charitable Foundation (Tax Evasion's branch perk; Ian, 2026-12-14: town-treasury donations lower the next
     * toll): a toll of {@code due} kept by a town where the traveller has {@code account} copper on the books. As
     * little as covers the toll at {@link #GIFT_WORTH} a copper is given from the account to the treasury, and the
     * purse owes what is left; with nothing on the books the toll stands.
     */
    public static Gift gift(long due, long account) {
        if (due <= 0) return new Gift(0, 0);
        long given = Math.min(Math.max(0, account), (due + GIFT_WORTH - 1) / GIFT_WORTH);
        return new Gift(given, Math.max(0, due - given * GIFT_WORTH));
    }

    /** The act's level for dodging {@code copper}: one per {@link #COPPER_PER_LEVEL}, 1 to {@link #MAX_LEVEL}. */
    public static int level(long copper) {
        return (int) Math.max(1, Math.min(MAX_LEVEL, copper / COPPER_PER_LEVEL));
    }

    /**
     * Whether a border crossed at {@code crossedAt} is the border's own business at {@code now}: it has waited
     * {@link #WAIT_TICKS} for a toll post to judge it, and none has ({@code clearedAt}, the last time a post passed
     * or caught this traveller; null for never) within {@link #CLEAR_TICKS} of the crossing.
     */
    public static boolean offRoad(long crossedAt, long now, Long clearedAt) {
        if (now - crossedAt < WAIT_TICKS) return false;
        return clearedAt == null || clearedAt < crossedAt - CLEAR_TICKS;
    }
}
