package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.FoodFluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Two batches of one food fluid are one fluid (#1051): NeoForge's sameness test looks past the {@link FoodFluids}
 * batch, so tanks, pipes, basins and drains mix two days of one soup instead of refusing it. Stacks without a batch
 * take the vanilla path untouched.
 */
@Mixin(value = FluidStack.class, remap = false)
abstract class FluidStackBatchMixin {
    @Inject(method = "isSameFluidSameComponents", at = @At("HEAD"), cancellable = true)
    private static void exile$sameButBatch(FluidStack first, FluidStack second, CallbackInfoReturnable<Boolean> cir) {
        if (FoodFluids.carriesBatch(first, second)) cir.setReturnValue(FoodFluids.sameButBatch(first, second));
    }
}
