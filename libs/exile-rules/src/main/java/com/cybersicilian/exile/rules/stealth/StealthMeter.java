package com.cybersicilian.exile.rules.stealth;

/**
 * The Rogue's Stealth (Throwing, Rogue branch: {@code throwing.stealth} at 30; design #185): staying unseen and unhit
 * fills it, being seen drains it, a hit empties it. Stealth Strike ({@code throwing.stealth_strike}) spends a full
 * meter; Vanish ({@code throwing.vanish}) refills it on a stealth-strike kill and hides the player for a moment.
 * Values run 0..1; one step is one second.
 */
public final class StealthMeter {
    private StealthMeter() {}

    /** Seconds unseen and unhit to fill from empty. */
    public static final double FILL_SECONDS = 10;
    /** Seconds plainly seen to drain from full. */
    public static final double DRAIN_SECONDS = 4;
    /** Seconds after a hit before Stealth starts to fill again. */
    public static final int HIT_LOCKOUT = 5;
    /** Ticks a Vanish keeps the player unseen. */
    public static final int VANISH_TICKS = 60;

    /**
     * The meter one second later.
     *
     * @param meter       the meter now, 0..1
     * @param noticed     the most anyone around noticed the player this second, 0..1
     * @param sinceHit    seconds since the player was last hurt
     */
    public static double step(double meter, double noticed, int sinceHit) {
        if (sinceHit < HIT_LOCKOUT) return 0;
        if (noticed >= Notice.SEEN) return Notice.clamp01(meter - noticed / DRAIN_SECONDS);
        return Notice.clamp01(meter + (1 - noticed) / FILL_SECONDS);
    }

    public static boolean full(double meter) { return meter >= 0.999; }
}
