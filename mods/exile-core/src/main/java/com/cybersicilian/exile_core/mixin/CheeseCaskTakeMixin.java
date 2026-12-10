package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.kitchen.SurfaceWork;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Taking an aged wheel from Expanded Delight's cheese cask trains Cooking, as pressing one in Meadow's cheese form does
 * ({@link CheeseFormTakeMixin}, #1590 item 2, #1640 item 3): the empty-hand use opens the work for its player
 * ({@link SurfaceWork}), and the wheel the cask pops is stamped and pays its maker. Pseudo and {@code require = 0}:
 * skipped without Expanded Delight.
 */
@Pseudo
@Mixin(targets = "ianm1647.expandeddelight.common.block.CheeseCaskBlock", remap = false)
abstract class CheeseCaskTakeMixin {
    @Inject(method = "useWithoutItem", at = @At("HEAD"), require = 0, remap = false)
    private void exile$takeBegins(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                                  CallbackInfoReturnable<InteractionResult> cir) { SurfaceWork.begin(player); }

    @ModifyArg(method = "useWithoutItem", require = 0, remap = false, index = 2,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lianm1647/expandeddelight/common/block/CheeseCaskBlock;popResource(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;)V"))
    private ItemStack exile$aged(Level level, BlockPos pos, ItemStack wheel) {
        SurfaceWork.made(wheel, level, SurfaceWork.PRESS_XP, true);
        return wheel;
    }

    @Inject(method = "useWithoutItem", at = @At("RETURN"), require = 0, remap = false)
    private void exile$takeEnds(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                                CallbackInfoReturnable<InteractionResult> cir) { SurfaceWork.end(); }
}
