package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.soil.SoilAcidRain;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Acid rain on fallow farmland (#2641, {@link SoilAcidRain}): farmland with nothing standing on it has no crop stage
 * for the rain to ride on, so its own random tick in sulphurous rain leaches it. A crop on it is leached by its
 * growth instead, never both.
 */
@Mixin(FarmBlock.class)
abstract class FallowAcidRainMixin {
    @Inject(method = "randomTick", at = @At("HEAD"))
    private void exile$acidRain(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (level.getBlockState(pos.above()).isAir()) SoilAcidRain.rained(level, pos, false);
    }
}
