package com.cybersicilian.exile_frontier.boss;

import net.minecraft.world.entity.player.Player;

/**
 * The Tolling Ring's two punishes (Ian, 2026-12-03: bring it into the fight), each a told move of its own
 * ({@link TollingRingCombos}): whoever stands under the crown for {@link #UNDER_TICKS} gets the drop, whoever hangs back
 * past {@link #HANGS_BACK} for {@link #BACK_TICKS} gets the swoop. Server side, each tick of the fight.
 */
final class TollingRingPunish {
    /** Under the crown: this close to under its middle, seen from above, and below it. */
    private static final double UNDER = 3.0;
    private static final int UNDER_TICKS = 40;
    /** Hanging back: this far off, seen from above. */
    private static final double HANGS_BACK = 13.0;
    private static final int BACK_TICKS = 40;

    private final TollingRingEntity ring;
    private final TollingRingCombos combos;
    private int underTicks;
    private int backTicks;

    TollingRingPunish(TollingRingEntity ring, TollingRingCombos combos) {
        this.ring = ring;
        this.combos = combos;
    }

    /** Counts who hides under it and who hangs back; when {@code free} (nothing else told), opens the punish due. */
    void tick(boolean free) {
        Player under = null;
        Player back = null;
        double farthest = HANGS_BACK;
        for (Player p : ring.playersInReach()) {
            double d = Math.hypot(p.getX() - ring.getX(), p.getZ() - ring.getZ());
            if (d < UNDER && p.getY() < ring.getY()) under = p;
            if (d >= farthest) {
                farthest = d;
                back = p;
            }
        }
        boolean moving = combos.busy(); // its own moves bring it low: that's the window, not a hiding place
        underTicks = under == null || moving ? 0 : underTicks + 1;
        backTicks = back == null || moving ? 0 : backTicks + 1;
        if (!free || moving) return;
        if (underTicks >= UNDER_TICKS && combos.open(under, TollingRingCombos.Move.DROP)) {
            underTicks = 0;
        } else if (backTicks >= BACK_TICKS && combos.open(back, TollingRingCombos.Move.SWOOP)) {
            backTicks = 0;
        }
    }
}
