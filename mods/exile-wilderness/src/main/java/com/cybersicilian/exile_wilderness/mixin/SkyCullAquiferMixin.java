package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.noise.SkyCull;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Over the skyline ({@link SkyCull}) open ground is air: no search through the twelve nearest aquifers for it. */
@Mixin(Aquifer.NoiseBasedAquifer.class)
public abstract class SkyCullAquiferMixin {
    @Shadow @Final private NoiseChunk noiseChunk;
    @Shadow protected boolean shouldScheduleFluidUpdate;

    @Inject(method = "computeSubstance", cancellable = true, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/level/levelgen/Aquifer$FluidPicker;computeFluid(III)Lnet/minecraft/world/level/levelgen/Aquifer$FluidStatus;"))
    private void exile$openSky(DensityFunction.FunctionContext at, double density, CallbackInfoReturnable<BlockState> cir) {
        if (at.blockY() > ((SkyCull.Holder) noiseChunk).exile$skyline()) {
            shouldScheduleFluidUpdate = false;
            cir.setReturnValue(Blocks.AIR.defaultBlockState());
        }
    }
}
