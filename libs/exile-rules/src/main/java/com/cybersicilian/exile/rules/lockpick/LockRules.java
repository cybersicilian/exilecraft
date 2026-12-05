package com.cybersicilian.exile.rules.lockpick;

/**
 * The numbers behind a pick (#1431): how much tension a picker has and how often a pin oversets, from the lock's
 * {@link LockTier} and the picker's Lockpicking bonuses, and when a town lock is shut.
 */
public final class LockRules {
    /** Ticks in a Minecraft day. */
    public static final long DAY = 24000;
    /** A town lock shuts at dusk (13000) and opens at dawn (23000), as villagers go to bed and rise. */
    public static final long DUSK = 13000, DAWN = 23000;

    private LockRules() {}

    /**
     * What one attempt on a lock is like.
     *
     * @param tier     the lock
     * @param tension  lifts before the wrench slips and every pin drops
     * @param overset  the chance a pin lifted home oversets (and every pin drops)
     * @param freeSprings whether a pin that doesn't bind costs no tension (Feather Touch)
     */
    public record Difficulty(LockTier tier, int tension, double overset, boolean freeSprings) {
        public int pins() { return tier.pins; }

        /** The same attempt with Feather Touch. */
        public Difficulty withFreeSprings() { return new Difficulty(tier, tension, overset, true); }
    }

    /**
     * The attempt for a picker with these Lockpicking bonuses (each 0 untrained to its at-99 value).
     *
     * @param steadyHand extra tension, as a fraction of the lock's (0.6 at 99 gives 60% more lifts)
     * @param lightTouch how much less often pins overset (0.8 at 99 cuts it by four fifths)
     */
    public static Difficulty difficulty(LockTier tier, double steadyHand, double lightTouch) {
        return difficulty(tier, steadyHand, lightTouch, 0);
    }

    /** As {@link #difficulty(LockTier, double, double)}, with {@code extraLifts} more tension from a perk. */
    public static Difficulty difficulty(LockTier tier, double steadyHand, double lightTouch, int extraLifts) {
        double hand = clamp(steadyHand, 0, 2), touch = clamp(lightTouch, 0, 1);
        int tension = (int) Math.round(tier.tension * (1 + hand)) + Math.max(0, extraLifts);
        return new Difficulty(tier, tension, tier.overset * (1 - touch), false);
    }

    /** Whether a town lock (one that shuts only at night) is shut at {@code dayTime}; owners' own locks always are. */
    public static boolean shut(boolean nightly, long dayTime) {
        if (!nightly) return true;
        long t = Math.floorMod(dayTime, DAY);
        return t >= DUSK && t < DAWN;
    }

    /**
     * What a lock is to one player right now (#1449): what the look-at panel says of it, whether the padlock is drawn,
     * and whether their client refuses the door before the server does.
     */
    public enum Access {
        /** They hold its key: its owner, or on a player owner's team. */
        YOURS,
        /** They picked it, and it is still open to them. */
        PICKED,
        /** A town lock, open by day. */
        OPEN,
        /** Shut against them; a pick may open it. */
        SHUT,
        /** A player's lock, shut against them; no pick fits. */
        BARRED;

        /** Whether it keeps them out. */
        public boolean keepsOut() { return this == SHUT || this == BARRED; }
    }

    /**
     * The lock's {@link Access} for a player: {@code key} when they hold it, {@code picked} while their pick's pass
     * lasts, then by the hour ({@link #shut}) and whether it is a player's lock. Keeps them out exactly when Exile
     * Core's {@code Locks.keepsOut} does (creative and spectators aside).
     */
    public static Access access(boolean playerLock, boolean nightly, boolean key, boolean picked, long dayTime) {
        if (key) return Access.YOURS;
        if (picked) return Access.PICKED;
        if (!shut(nightly, dayTime)) return Access.OPEN;
        return playerLock ? Access.BARRED : Access.SHUT;
    }

    /** Durability a pick loses from this lift: the lock's wear when the pins dropped, else none. */
    public static int wear(LockTier tier, PickSession.Feel feel) {
        return feel.dropped() ? tier.wear : 0;
    }

    /**
     * As {@link #wear(LockTier, PickSession.Feel)}, halved for careful hands: an odd half rounds up when {@code roll}
     * (in [0, 1)) is under one half, so a pick wears half as fast on average.
     */
    public static int wear(LockTier tier, PickSession.Feel feel, boolean careful, double roll) {
        int w = wear(tier, feel);
        if (!careful) return w;
        return w / 2 + (w % 2 == 1 && roll < 0.5 ? 1 : 0);
    }

    /** The first game time at or after {@code gameTime} whose day time is dawn, given the current {@code dayTime}. */
    public static long nextDawn(long gameTime, long dayTime) {
        long t = Math.floorMod(dayTime, DAY);
        long wait = t <= DAWN ? DAWN - t : DAY - t + DAWN;
        return gameTime + wait;
    }

    private static double clamp(double v, double lo, double hi) {
        return Double.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v));
    }
}
