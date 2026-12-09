package com.cybersicilian.exile_wilderness.mixin.compat.flowingfluids;

import com.cybersicilian.exile_wilderness.block.RunningFluid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Flowing Fluids asks {@code FFConfig.dontTickAtLocation} before it moves fluid at a place on a scheduled tick (and
 * before its random refill and evaporation); it is meant for "no player near". A running block answers yes, so its
 * stream holds still ({@link RunningFluid}). Flowing Fluids then looks again in 10 to 20 seconds, and the answer stays
 * yes until the block is opened and turns plain.
 */
@Pseudo
@Mixin(targets = "traben.flowing_fluids.config.FFConfig", remap = false)
abstract class RunningHoldsMixin {
    @Inject(method = "dontTickAtLocation", at = @At("HEAD"), cancellable = true)
    private void exileWilderness$runningHolds(BlockPos pos, LevelAccessor level, CallbackInfoReturnable<Boolean> cir) {
        if (RunningFluid.is(level.getBlockState(pos))) {
            cir.setReturnValue(true);
        }
    }
}
