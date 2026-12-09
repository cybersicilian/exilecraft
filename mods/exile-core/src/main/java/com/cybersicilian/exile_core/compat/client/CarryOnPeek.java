package com.cybersicilian.exile_core.compat.client;

import net.minecraft.world.entity.player.Player;
import tschipp.carryon.common.carry.CarryOnData;
import tschipp.carryon.common.carry.CarryOnDataManager;

/**
 * Whether the local player carries something with Carry On, and whether it is heavy, for the body's living states
 * ({@code anim/client/LivingMoves}, #2886). Carry On syncs its carry data to the client; Core's {@code CarryOnCompat}
 * writes the lift's class into it ({@code exile_carry_weight}), so a heavy block leans the body back. A carried
 * creature counts as heavy. Only loaded with Carry On; called every half second.
 */
public final class CarryOnPeek {
    /** Same bits as LivingMoves: carrying, carrying heavy. */
    static final int CARRYING = 1 << 14, CARRYING_HEAVY = 1 << 15;
    static final String WEIGHT = "exile_carry_weight", HEAVY = "HEAVY";

    private CarryOnPeek() {}

    public static int of(Player p) {
        CarryOnData data = CarryOnDataManager.getCarryData(p);
        if (!data.isCarrying()) return 0;
        boolean heavy = data.isCarrying(CarryOnData.CarryType.ENTITY) || HEAVY.equals(data.getNbt().getString(WEIGHT));
        return CARRYING | (heavy ? CARRYING_HEAVY : 0);
    }
}
