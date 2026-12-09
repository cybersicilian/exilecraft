package com.hbm.ntm.fuel;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A bucket of a fluid that is never poured into the world (hydrogen fluoride, uranium hexafluoride): it fills and
 * empties tanks, pipes and machines through the fluid-handler capability, which reads the fluid from
 * {@link BucketItem#content}, and refuses to place a block. These fluids have no block, so pouring one would only
 * delete it.
 */
public class SealedBucketItem extends BucketItem {
    public SealedBucketItem(Fluid fluid, Properties props) { super(fluid, props); }

    @Override
    public boolean emptyContents(@Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult hit) {
        return false;
    }

    /** NeoForge's overload with the container stack; no {@code @Override}, so this compiles whether or not it exists. */
    public boolean emptyContents(@Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult hit,
                                 @Nullable net.minecraft.world.item.ItemStack container) {
        return false;
    }
}
