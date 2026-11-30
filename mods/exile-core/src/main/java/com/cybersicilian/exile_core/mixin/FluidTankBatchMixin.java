package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.FoodFluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A food fluid poured into a tank that already holds some averages the two batch days by volume (#1051). NeoForge's
 * {@link FluidTank} is the tank under Create's fluid tanks, basins, item drains and spouts, so one hook covers them;
 * this runs just before {@code fill} grows the stack, for the amount it will take.
 */
@Mixin(value = FluidTank.class, remap = false)
abstract class FluidTankBatchMixin {
    @Shadow protected FluidStack fluid;
    @Shadow protected int capacity;

    @Shadow public abstract boolean isFluidValid(FluidStack stack);

    @Inject(method = "fill", at = @At("HEAD"))
    private void exile$mixBatches(FluidStack resource, IFluidHandler.FluidAction action, CallbackInfoReturnable<Integer> cir) {
        if (action.simulate() || resource.isEmpty() || fluid.isEmpty() || !FoodFluids.carriesBatch(fluid, resource)) return;
        if (!isFluidValid(resource) || !FluidStack.isSameFluidSameComponents(fluid, resource)) return;
        FoodFluids.mixInto(fluid, resource, Math.min(capacity - fluid.getAmount(), resource.getAmount()));
    }
}
