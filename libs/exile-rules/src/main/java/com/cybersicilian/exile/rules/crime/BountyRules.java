package com.cybersicilian.exile.rules.crime;

/**
 * The bounty a town posts on a raid leader who got away (docs/progression/skills-niche-6.md § Bounty Hunting; Ian,
 * 2026-12-14: a wanted poster on the reeve's board, paid from the town treasury, #1501). Pure: the poster is Exile
 * Legends' clear-the-lair card ({@code reeve/LairAsks}), the paying and the retainer its {@code reeve/Posters}. Coin
 * moves from the treasury to the hunter; none is made, so a poor town pays what it has.
 */
public final class BountyRules {
    /** A poster's bounty in copper: this for a leader who got away once, more for each time after, never above the most. */
    public static final long BASE_COPPER = 150, PER_ESCAPE_COPPER = 75, MOST_COPPER = 600;
    /** Bounty Hunting's Wanted: the level, and how near a poster's target must be to show on its taker's compass. */
    public static final int WANTED = 20;
    public static final double WANTED_REACH = 128;
    /** Retainer: what a town pays a hunter who cleared a poster of its own, and how many days apart. */
    public static final long RETAINER_COPPER = 60;
    public static final int RETAINER_DAYS = 7;

    private BountyRules() {}

    /** What the poster offers for a leader who has got away {@code escapes} times (once, to have a poster at all). */
    public static long posted(int escapes) {
        long more = (long) Math.max(0, escapes - 1) * PER_ESCAPE_COPPER;
        return Math.min(MOST_COPPER, BASE_COPPER + more);
    }

    /** One hunter's equal share of a poster cleared by a party of {@code hunters}; the odd copper stays with the town. */
    public static long share(long posted, int hunters) {
        return Math.max(0, posted) / Math.max(1, hunters);
    }

    /**
     * What one hunter is paid: their share raised by Bounty Hunting's {@code bounty_coin} bonus (0 to 1), never more
     * than the treasury holds.
     */
    public static long pays(long share, double bountyCoin, long treasury) {
        double bonus = Math.max(0, Math.min(1, bountyCoin));
        return Math.max(0, Math.min(Math.max(0, treasury), Math.round(Math.max(0, share) * (1 + bonus))));
    }

    /**
     * Whether a town pays a hunter's retainer today: they have the perk, cleared at least one of its posters, none of
     * its raid leaders is at large (the roads are kept), and {@link #RETAINER_DAYS} have passed since it last paid
     * them or, never having paid, since their last poster.
     */
    public static boolean retainerDue(boolean hasPerk, int cleared, boolean leaderAtLarge, long lastPaidDay, long today) {
        return hasPerk && cleared > 0 && !leaderAtLarge && today - lastPaidDay >= RETAINER_DAYS;
    }

    /** A week's retainer out of {@code treasury}. */
    public static long retainer(long treasury) {
        return Math.max(0, Math.min(RETAINER_COPPER, treasury));
    }

    /** Wanted: whether a poster's target shows on a hunter's compass. */
    public static boolean shown(int bountyHunting, boolean tookPoster, double distance) {
        return bountyHunting >= WANTED && tookPoster && distance <= WANTED_REACH;
    }
}
