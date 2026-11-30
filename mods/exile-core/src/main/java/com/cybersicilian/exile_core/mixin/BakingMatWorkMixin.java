package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.kitchen.SurfaceWork;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Rolling on Ube's Delight's baking mat trains Cooking (#708): {@code processItemUsingTool} opens the work for its
 * player ({@link SurfaceWork}) and each stack {@code spawnResults} hands out is stamped and paid. Pseudo and
 * {@code require = 0}: skipped without Ube's Delight.
 */
@Pseudo
@Mixin(targets = "com.chefmooon.ubesdelight.common.block.entity.neoforge.BakingMatBlockEntityImpl")
abstract class BakingMatWorkMixin extends BlockEntity {
    private BakingMatWorkMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "processItemUsingTool", at = @At("HEAD"), require = 0)
    private void exile$rollBegins(ItemStack tool, Player player, CallbackInfoReturnable<Boolean> cir) { SurfaceWork.begin(player); }

    @Inject(method = "processItemUsingTool", at = @At("RETURN"), require = 0)
    private void exile$rollEnds(ItemStack tool, Player player, CallbackInfoReturnable<Boolean> cir) { SurfaceWork.end(); }

    @Inject(method = "spawnResults", at = @At("HEAD"), require = 0)
    private void exile$rolled(List<ItemStack> results, CallbackInfo ci) {
        if (level != null) for (ItemStack r : results) SurfaceWork.made(r, level, SurfaceWork.ROLL_XP);
    }
}
