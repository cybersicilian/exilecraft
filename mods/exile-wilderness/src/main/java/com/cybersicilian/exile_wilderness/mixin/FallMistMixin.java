package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.sky.FallFoot;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.WaterFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client: a waterfall that ends in the Welkin's air breathes mist at its foot ({@link FallFoot#mist}). */
@Mixin(WaterFluid.class)
public abstract class FallMistMixin {
    @Inject(method = "animateTick", at = @At("TAIL"))
    private void exileWilderness$fallMist(Level level, BlockPos pos, FluidState state, RandomSource random, CallbackInfo ci) {
        FallFoot.mist(level, pos, state, random);
    }
}
