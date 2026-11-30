package com.cybersicilian.exile_core.garbage;

import com.cybersicilian.exile_core.food.ExileFood;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * Where garbage comes from and where lost items end up: finishing a food or drink with a row in {@link GarbageTable}
 * leaves garbage; rot that is thrown away and despawns becomes garbage; a garbage or tailings item that would
 * despawn lands as a heap on the ground when it can, so nothing is disposed of by waiting.
 */
public final class GarbageEvents {
    /** How long a heap item that cannot land yet waits before trying again, in ticks. */
    private static final int RETRY_TICKS = 1200;

    @SubscribeEvent
    public void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int n = GarbageTable.INSTANCE.garbageFor(event.getItem());
        if (n <= 0) return;
        ItemStack garbage = new ItemStack(GarbageRegistry.GARBAGE_ITEM.get(), n);
        if (!player.getInventory().add(garbage)) player.drop(garbage, false);
    }

    @SubscribeEvent
    public void onExpire(ItemExpireEvent event) {
        ItemEntity entity = event.getEntity();
        ItemStack stack = entity.getItem();
        if (stack.is(ExileFood.ROT.get())) {
            entity.setItem(new ItemStack(GarbageRegistry.GARBAGE_ITEM.get(), stack.getCount()));
            keep(event);
            return;
        }
        if (!(entity.level() instanceof ServerLevel level) || !(stack.getItem() instanceof BlockItem item)
                || !(stack.is(GarbageRegistry.GARBAGE_ITEMS) || stack.is(GarbageRegistry.TAILINGS_ITEMS))) return;
        BlockPos pos = entity.blockPosition();
        BlockState at = level.getBlockState(pos);
        Block block = item.getBlock();
        if (at.canBeReplaced() && at.getFluidState().isEmpty() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && level.isUnobstructed(block.defaultBlockState(), pos, CollisionContext.empty())) {
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            stack.shrink(1);
            if (stack.isEmpty()) return;
        }
        keep(event);
    }

    /** Keeps the item entity alive {@link #RETRY_TICKS} more. */
    private static void keep(ItemExpireEvent event) {
        event.setExtraLife(RETRY_TICKS);
    }
}
