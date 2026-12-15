package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.kitchen.SurfaceWork;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A dish fried on Farmer's Delight's placed skillet is cooked like one from any station (#3327). The skillet cooks on
 * its own and drops the dish through {@code ItemUtils.spawnItemEntity}, naming no player, so its
 * {@code cookAndOutputItems(ItemStack, Level)} is a hot pass ({@link SurfaceWork#beginHot}) over the stack it holds:
 * {@link FarmersItemDropMixin} stamps the dish dropped during it, with the raw item's loads, and pays the last player
 * to use the skillet (block tag {@code exile_core:kitchen/vessels}). Pseudo and {@code require = 0}: skipped without
 * Farmer's Delight. The skillet held in the hand cooks elsewhere (its item) and is not covered.
 */
@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.entity.SkilletBlockEntity")
abstract class SkilletDishMixin extends BlockEntity {
    private SkilletDishMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "cookAndOutputItems", at = @At("HEAD"), require = 0)
    private void exile$fryBegins(ItemStack cooking, Level level, CallbackInfo ci) {
        SurfaceWork.beginHot(this);
        SurfaceWork.cooking(cooking);
    }

    @Inject(method = "cookAndOutputItems", at = @At("RETURN"), require = 0)
    private void exile$fryEnds(ItemStack cooking, Level level, CallbackInfo ci) { SurfaceWork.endHot(); }
}
