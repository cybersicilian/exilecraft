package com.cybersicilian.exile.rules;

/**
 * Percussive Maintenance's thump on Create's popped machines (#1275, #1280): the odds, Spite Fix's "broke twice in a
 * day" and Rattle Test's pitch. Game times are ticks; {@link #NEVER} is a spot that never popped before.
 */
public final class ThumpRules {
    /** A thump's odds: one in ten, one in three from Good Thump. */
    public static final double BASE = 0.1, GOOD_THUMP = 1 / 3.0;
    /** One Minecraft day, in ticks: Spite Fix's window and Fixed It's guard. */
    public static final long DAY = 24000;
    /** The pop time of a spot with no earlier pop. */
    public static final long NEVER = Long.MIN_VALUE;
    /** Rattle Test's pitch for a still machine and for one at Create's speed limit. */
    public static final float STILL_PITCH = 0.5f, LIMIT_PITCH = 2f;

    private ThumpRules() {}

    /** The chance one thump works: Good Thump's odds or the base, plus the skill's bonus, at most 1. */
    public static double chance(boolean goodThump, double bonus) {
        return Math.min(1, Math.max(0, (goodThump ? GOOD_THUMP : BASE) + bonus));
    }

    /** Spite Fix: whether a pop at {@code time} came within a day of the spot's pop before it ({@code prior}). */
    public static boolean brokeTwiceInADay(long prior, long time) {
        return prior != NEVER && time >= prior && time - prior <= DAY;
    }

    /** Rattle Test: the rattle's pitch, rising linearly from still to Create's speed limit, and no higher past it. */
    public static float rattlePitch(float speed, float limit) {
        float share = limit <= 0 ? 1 : Math.min(1, Math.abs(speed) / limit);
        return STILL_PITCH + (LIMIT_PITCH - STILL_PITCH) * share;
    }
}
