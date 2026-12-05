package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.noise.NoiseRewiring;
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
 * SeaHolderMixin's other half (#1636): a spline's coordinate maps its function's value itself and never goes through
 * HolderHolder.mapAll, and Tectonic reads its continents almost only so (height, factor, jaggedness, erosion, ridges
 * and the biome climate), so without this the coast, the home land and the lift reach none of them.
 */
@Mixin(DensityFunctions.Spline.Coordinate.class)
public abstract class SeaCoordinateMixin {
    @Shadow
    @Final
    private Holder<DensityFunction> function;

    @Inject(method = "mapAll", at = @At("HEAD"), cancellable = true)
    private void exile$boundarySea(DensityFunction.Visitor visitor,
                                   CallbackInfoReturnable<DensityFunctions.Spline.Coordinate> cir) {
        DensityFunction wrapped = SeaWiring.wrap(function, visitor);
        if (wrapped == null) {
            wrapped = NoiseRewiring.wrap(function, visitor); // the Welkin
        }
        if (wrapped != null) {
            cir.setReturnValue(new DensityFunctions.Spline.Coordinate(Holder.direct(wrapped)));
        }
    }
}
