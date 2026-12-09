package com.cybersicilian.exile_wilderness.mixin.compat.flowingfluids;

import com.cybersicilian.exile_wilderness.block.RunningFluid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every amount Flowing Fluids sets on a fluid block goes through these two helpers, which put back plain fluid. On a
 * running block they set the amount on the running block instead, so a bucket, a pump or water pouring in changes how
 * much it holds and keeps its heading ({@link RunningFluid}). None left still clears it to air, as before.
 */
@Pseudo
@Mixin(targets = "traben.flowing_fluids.FFFluidUtils", remap = false)
abstract class RunningKeepsMixin {
    @Inject(method = "setFluidStateAtPosToNewAmount", at = @At("HEAD"), cancellable = true)
    private static void exileWilderness$keepRunning(LevelAccessor level, BlockPos pos, Fluid fluid, int amount,
                                                    CallbackInfoReturnable<Boolean> cir) {
        exileWilderness$set(level, pos, fluid, amount, cir);
    }

    @Inject(method = "setFluidAmountInPlace", at = @At("HEAD"), cancellable = true)
    private static void exileWilderness$keepRunningInPlace(LevelAccessor level, BlockPos pos, Fluid fluid, int amount,
                                                           CallbackInfoReturnable<Boolean> cir) {
        exileWilderness$set(level, pos, fluid, amount, cir);
    }

    @Unique
    private static void exileWilderness$set(LevelAccessor level, BlockPos pos, Fluid fluid, int amount,
                                            CallbackInfoReturnable<Boolean> cir) {
        BlockState kept = RunningFluid.withAmount(level.getBlockState(pos), fluid, amount);
        if (kept != null) {
            cir.setReturnValue(level.setBlock(pos, kept, 3));
        }
    }
}
