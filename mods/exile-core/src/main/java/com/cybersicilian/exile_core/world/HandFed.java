package com.cybersicilian.exile_core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A container used by hand in the world instead of through its screen (skeuomorphic first, #498), through the block's
 * own sided capabilities, so it needs no compile dependency on the mod: buckets and bottles go to its fluid handler;
 * any other held item is laid in one at a time through the top (the inputs); an empty hand takes what the sides give
 * (the finished goods), and when there is none, takes back the last thing laid in. A mod hook calls {@link #use} where
 * the block would open its screen (the keg: {@code KegHandUseMixin}).
 */
public final class HandFed {
    private HandFed() {}

    /** Server side. True when something moved. */
    public static boolean use(Level level, BlockPos pos, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty()) {
            if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, Direction.UP)) return true;
            return layIn(level, pos, player, held);
        }
        ItemStack taken = take(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN), false);
        if (taken.isEmpty()) taken = take(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP), true);
        if (taken.isEmpty()) return false;
        player.setItemInHand(hand, taken);
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5F, 1.0F);
        return true;
    }

    private static boolean layIn(Level level, BlockPos pos, Player player, ItemStack held) {
        IItemHandler top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        if (top == null || !ItemHandlerHelper.insertItem(top, held.copyWithCount(1), false).isEmpty()) return false;
        if (!player.getAbilities().instabuild) held.shrink(1);
        level.playSound(null, pos, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.4F, 1.4F);
        return true;
    }

    /** The whole stack of the first (or, {@code last}, the last) slot that gives anything. */
    private static ItemStack take(IItemHandler handler, boolean last) {
        if (handler == null) return ItemStack.EMPTY;
        int n = handler.getSlots();
        for (int i = 0; i < n; i++) {
            int slot = last ? n - 1 - i : i;
            ItemStack out = handler.extractItem(slot, handler.getStackInSlot(slot).getCount(), false);
            if (!out.isEmpty()) return out;
        }
        return ItemStack.EMPTY;
    }
}
