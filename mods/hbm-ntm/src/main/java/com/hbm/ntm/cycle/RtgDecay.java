package com.hbm.ntm.cycle;

/**
 * A Pu-238 pellet's decay (upstream {@code ItemRTGPellet}, {@code TileEntityMachineRTG}; plan § 2, keep row 11). A
 * pellet's output follows the age written on it when it first met a world, not the ticks it spent in an RTG: decay
 * does not care whether anyone draws the current. Pure Java.
 */
public final class RtgDecay {
    /** One in-game year: 168 days (docs/calendar.md). */
    public static final long YEAR = 168L * 24_000L;
    /** The pellet's half-life: two in-game years (Pu-238's is 88 real ones; shortened so it runs down in play). */
    public static final long HALF_LIFE = 2 * YEAR;
    /** FE a tick from a fresh pellet: a far post's lamp and a radio, not a base. */
    public static final int FRESH_FE = 10;

    private RtgDecay() {}

    /** Activity left, 1 when fresh. */
    public static double activity(long made, long now) {
        return now <= made ? 1 : Math.pow(0.5, (double) (now - made) / HALF_LIFE);
    }

    /** FE a tick the pellet gives now: it falls in whole steps, to nothing after about six and a half years. */
    public static int power(long made, long now) { return (int) Math.floor(FRESH_FE * activity(made, now)); }
}
