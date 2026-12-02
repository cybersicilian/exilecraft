package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.sea.SeaWiring;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Where a density function reference is mapped, the only point that still knows which registered function it names:
 * while SeaWiring is wiring the overworld, the continentalness function comes back wrapped for the Boundary Seas, and
 * any function NoiseRewiring has a wrap for (the Welkin's lift) comes back wrapped too.
 * Every other mapping (each chunk's noise, other dimensions) finds no wiring set and goes on as vanilla's.
 */
@Mixin(DensityFunctions.HolderHolder.class)
public abstract class SeaHolderMixin {
    @Shadow
    @Final
    private Holder<DensityFunction> function;

    @Inject(method = "mapAll", at = @At("HEAD"), cancellable = true)
    private void exile$boundarySea(DensityFunction.Visitor visitor, CallbackInfoReturnable<DensityFunction> cir) {
        DensityFunction wrapped = SeaWiring.wrap(function, visitor);
        if (wrapped == null) {
            wrapped = com.cybersicilian.exile_wilderness.world.noise.NoiseRewiring.wrap(function, visitor); // the Welkin
        }
        if (wrapped != null) {
            cir.setReturnValue(wrapped);
        }
    }
}
