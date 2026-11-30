package com.cybersicilian.exile.rules;

/**
 * The worn shield (Ian, 2026-11-30): a shield in the shield slot is raised as if held when the player holds use with
 * nothing in the off hand and nothing in the main hand takes the use first. It is drawn into the off hand for the block
 * and goes back to its slot once the player stops blocking.
 */
public final class WornShield {
    /** Ticks a drawn shield waits for the block to start before it goes back (the use arrives just after the draw). */
    public static final int GRACE_TICKS = 2;

    private WornShield() {}

    /** Whether a use with this hand state draws the worn shield. */
    public static boolean draws(boolean offHandEmpty, boolean shieldWorn) {
        return offHandEmpty && shieldWorn;
    }

    /** Whether a drawn shield goes back to its slot: the player isn't blocking with it and the grace is over. */
    public static boolean returns(long now, long drawnAt, boolean blockingWithOffHand) {
        return !blockingWithOffHand && now - drawnAt >= GRACE_TICKS;
    }
}
