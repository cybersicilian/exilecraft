package com.cybersicilian.exile_core.gear;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.EntityBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A worn tool is a tool, not a block (Ian, 2026-11-30). Some stackable block items pick up a durability bar in use
 * that their item never had: a loose rock or cobblestone used as a hammerstone (Exile: Tinkers' {@code HammerWear}).
 * Such a stack does not place. Placing it and mining it back would hand over a fresh stone and so wipe the wear,
 * and a half-worn pebble set down in the world is not a thing.
 *
 * <p>What still places: a stack whose item has durability of its own (it was a tool all along), food (a cake or a
 * pie is food first), and a block with a block entity, which can carry state of its own. Only the place step is
 * stopped; using the block in front of you (striking the knapping surface with the worn stone) goes on as usual.
 * Runs on both sides so the client does not predict a placement the server refuses.
 */
public final class WornPlacement {
    /** True when this stack's durability came from use, not from its item. */
    public static boolean wornInUse(ItemStack stack) {
        return stack.has(DataComponents.MAX_DAMAGE) && !stack.getItem().components().has(DataComponents.MAX_DAMAGE);
    }

    /** True when this stack is a block item that may not be placed because it is worn. */
    public static boolean barred(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item
                && wornInUse(stack)
                && !stack.has(DataComponents.FOOD)
                && !(item.getBlock() instanceof EntityBlock);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.isCanceled() && barred(event.getItemStack())) event.setUseItem(TriState.FALSE);
    }
}
