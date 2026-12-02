package com.cybersicilian.exile_core.elytra;

import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.inventory.BackSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Shares flight-stack selection between the client start check, server start and ongoing flight ticks. */
public final class BackFlight {
    private BackFlight() {}

    /** Keep flight-capable chest equipment first; otherwise use the live back stack if it can fly, then wings grown. */
    public static ItemStack flier(LivingEntity entity, ItemStack chest) {
        if (chest.canElytraFly(entity)) return chest;
        ItemStack back = BackSlot.get(entity);
        if (back.canElytraFly(entity)) return back;
        // a body with wings of its own (docs/characters.md, Aerieborn): a fresh pair each time, so nothing wears out
        return entity instanceof Player p && Characters.has(p, CharacterVerbs.WINGS) ? new ItemStack(Items.ELYTRA) : chest;
    }
}
