package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile_frontier.boss.Recurrence;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;

/** A charger accepts a Starseed as an action, so it has no inventory to drain or save. */
record CannonFeed(ServerLevel level, BlockPos cradle) implements IItemHandler {
    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) ->
                level instanceof ServerLevel server && CannonChargers.isCradle(server, pos)
                        && CannonChargers.inCannon(server, pos) ? new CannonFeed(server, pos.immutable()) : null,
                Blocks.LODESTONE);
    }

    @Override public int getSlots() { return 1; }
    @Override public int getSlotLimit(int slot) { return slot == 0 ? 1 : 0; }
    @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return slot == 0 && Recurrence.isStarseed(stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return isItemValid(slot, stack) ? Recurrence.insertStarseed(level, cradle, stack, simulate) : stack;
    }
}
