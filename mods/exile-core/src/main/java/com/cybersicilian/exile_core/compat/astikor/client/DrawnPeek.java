package com.cybersicilian.exile_core.compat.astikor.client;

import com.cybersicilian.exile_core.compat.astikor.CartLoad;
import com.cybersicilian.exile_core.compat.astikor.WheelbarrowEntity;
import com.jusipat.astikorcartsredux.entity.AbstractDrawnEntity;
import net.minecraft.world.entity.player.Player;

/**
 * What the local player draws by hand, for the body's living states ({@code anim/client/LivingMoves}, #2886): a
 * wheelbarrow pushed ahead or a hand cart pulled behind, and whether its load is heavy (half its capacity or more by
 * weight, {@link CartLoad}), which leans the body harder, as a load slows you (docs: Vehicles like Eco). Only loaded
 * with Astikor; called every half second.
 */
public final class DrawnPeek {
    /** Same bits as LivingMoves: pushing a barrow, pulling a cart, hauling heavy. */
    static final int BARROW = 1 << 5, HAND_CART = 1 << 6, HAULING_HEAVY = 1 << 7;
    static final float HEAVY = 0.5F;
    static final double REACH = 4.0;

    private DrawnPeek() {}

    public static int of(Player p) {
        if (p.getVehicle() != null) return 0;
        for (AbstractDrawnEntity drawn : p.level().getEntitiesOfClass(AbstractDrawnEntity.class, p.getBoundingBox().inflate(REACH))) {
            if (drawn.getPulling() != p) continue;
            int s = drawn instanceof WheelbarrowEntity ? BARROW : HAND_CART;
            if (drawn instanceof CartLoad load && load.exile$load() >= HEAVY) s |= HAULING_HEAVY;
            return s;
        }
        return 0;
    }
}
