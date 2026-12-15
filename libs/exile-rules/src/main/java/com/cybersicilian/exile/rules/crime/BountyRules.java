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

    /** Bring Them In: the level, how beaten a foe must be to be bound (its health as a share), and what alive pays. */
    public static final int BRING_THEM_IN = 45;
    public static final double BEATEN_SHARE = 0.25;
    public static final long ALIVE_TIMES = 2;
    /** A bound foe is handed over once it is this near a guard of the town that posted it (blocks). */
    public static final double HAND_OVER_REACH = 6;
    /** Most Wanted: the level, and how often a leader must have got away to be a realm's most wanted. */
    public static final int MOST_WANTED = 99, MOST_WANTED_ESCAPES = 3;
    /** Ask Around: a town's people have seen a leader whose camp lies within this many blocks of them. */
    public static final double ASKED_REACH = 1500;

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

    /** What the poster pays for a leader handed to the watch alive: {@link #ALIVE_TIMES} the bounty ("alive pays better"). */
    public static long posted(int escapes, boolean alive) {
        return posted(escapes) * (alive ? ALIVE_TIMES : 1);
    }

    /** Whether a foe is beaten enough to bind: alive, at or under {@link #BEATEN_SHARE} of its health. */
    public static boolean beaten(double health, double maxHealth) {
        return health > 0 && maxHealth > 0 && health <= maxHealth * BEATEN_SHARE;
    }

    /** Bring Them In: whether a hunter's rope binds a foe: skilled, a poster stands for it, it is beaten and not yet bound. */
    public static boolean binds(int bountyHunting, boolean posterStands, boolean beaten, boolean alreadyBound) {
        return bountyHunting >= BRING_THEM_IN && posterStands && beaten && !alreadyBound;
    }

    /** Whether a bound foe stays bound: its hunter is in the world and still holds its rope. */
    public static boolean held(boolean hunterHere, boolean ropeInHunterHand) {
        return hunterHere && ropeInHunterHand;
    }

    /** Whether a bound foe is handed over: still held, and a guard of the posting town within {@link #HAND_OVER_REACH}. */
    public static boolean handedOver(boolean held, double toNearestGuard) {
        return held && toNearestGuard <= HAND_OVER_REACH;
    }

    /**
     * Most Wanted: whether a leader at large is the realm's most wanted: it has got away at least
     * {@link #MOST_WANTED_ESCAPES} times, and no leader at large has got away more often.
     */
    public static boolean mostWanted(int escapes, int mostEscapesAtLarge) {
        return escapes >= MOST_WANTED_ESCAPES && escapes >= mostEscapesAtLarge;
    }

    /** Whether a hunter may take the most wanted's poster from a board that is not its own town's. */
    public static boolean takesMostWanted(int bountyHunting) {
        return bountyHunting >= MOST_WANTED;
    }

    /**
     * Ask Around: whether a town's people have seen a poster's leader: it raids their town, or its camp lies within
     * {@link #ASKED_REACH} blocks of them.
     */
    public static boolean passedThisWay(boolean raidsTheirTown, double campFromTown) {
        return raidsTheirTown || campFromTown <= ASKED_REACH;
    }
}
