package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.kitchen.SurfaceWork;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Cutting on Farmer's Delight's board trains Cooking (#708): the cut is open hand work for its player
 * ({@link SurfaceWork}) while {@code processStoredItemUsingTool} runs; {@link FarmersItemDropMixin} stamps each
 * piece the board drops. Pseudo and {@code require = 0}: skipped without Farmer's Delight.
 */
@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.entity.CuttingBoardBlockEntity")
abstract class CuttingBoardWorkMixin {
    @Inject(method = "processStoredItemUsingTool", at = @At("HEAD"), require = 0)
    private void exile$cutBegins(ItemStack tool, Player player, CallbackInfoReturnable<Boolean> cir) { SurfaceWork.begin(player); }

    @Inject(method = "processStoredItemUsingTool", at = @At("RETURN"), require = 0)
    private void exile$cutEnds(ItemStack tool, Player player, CallbackInfoReturnable<Boolean> cir) { SurfaceWork.end(); }
}
