package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
        return use(level, pos, player, hand, false);
    }

    /**
     * As {@link #use(Level, BlockPos, Player, InteractionHand)}; when {@code stir} (a vessel on the fire), an empty hand
     * with nothing finished to take stirs what is in it ({@link Cue#stirred}) instead of taking the last thing back.
     * Stirring moves nothing; it still returns true.
     */
    public static boolean use(Level level, BlockPos pos, Player player, InteractionHand hand, boolean stir) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.isEmpty()) {
            if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, Direction.UP)) return true;
            return layIn(level, pos, player, held);
        }
        IItemHandler top = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        ItemStack taken = take(level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN), false, false);
        if (taken.isEmpty() && stir && !take(top, true, true).isEmpty()) {
            if (level instanceof ServerLevel server) Cue.stirred(server, pos);
            return true;
        }
        if (taken.isEmpty()) taken = take(top, true, false);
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

    /** The whole stack of the first (or, {@code last}, the last) slot that gives anything; {@code simulate} leaves it. */
    private static ItemStack take(IItemHandler handler, boolean last, boolean simulate) {
        if (handler == null) return ItemStack.EMPTY;
        int n = handler.getSlots();
        for (int i = 0; i < n; i++) {
            int slot = last ? n - 1 - i : i;
            ItemStack out = handler.extractItem(slot, handler.getStackInSlot(slot).getCount(), simulate);
            if (!out.isEmpty()) return out;
        }
        return ItemStack.EMPTY;
    }
}
