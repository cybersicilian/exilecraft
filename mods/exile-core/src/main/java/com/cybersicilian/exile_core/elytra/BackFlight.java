package com.cybersicilian.exile_core.elytra;

import com.cybersicilian.exile_core.inventory.BackSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Shares flight-stack selection between the client start check, server start and ongoing flight ticks. */
public final class BackFlight {
    private BackFlight() {}

    /** Keep flight-capable chest equipment first; otherwise use the live back stack if it can fly. */
    public static ItemStack flier(LivingEntity entity, ItemStack chest) {
        if (chest.canElytraFly(entity)) return chest;
        ItemStack back = BackSlot.get(entity);
        return back.canElytraFly(entity) ? back : chest;
    }
}
