package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.kitchen.SurfaceWork;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Farmer's Delight drops its cutting board's pieces through {@code ItemUtils.spawnItemEntity}; while a cut is open
 * ({@link CuttingBoardWorkMixin}) each piece is stamped and pays its cutter (#708). Every other drop passes untouched.
 */
@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.utility.ItemUtils")
abstract class FarmersItemDropMixin {
    @Inject(method = "spawnItemEntity", at = @At("HEAD"), require = 0)
    private static void exile$pieceCut(Level level, ItemStack stack, double x, double y, double z,
                                       double dx, double dy, double dz, CallbackInfo ci) {
        SurfaceWork.made(stack, level, SurfaceWork.CUT_XP);
    }
}
