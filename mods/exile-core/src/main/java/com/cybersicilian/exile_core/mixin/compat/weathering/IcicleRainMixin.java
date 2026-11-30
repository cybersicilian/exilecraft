package com.cybersicilian.exile_core.mixin.compat.weathering;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.ordana.immersive_weathering.blocks.IcicleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Icicles melt, drip and grow by the storm over them, not vanilla's world-wide weather (#650). */
@Mixin(value = IcicleBlock.class, remap = false)
abstract class IcicleRainMixin {
    private static final String RAIN = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z";
    private static final String THUNDER = "Lnet/minecraft/server/level/ServerLevel;isThundering()Z";

    @Redirect(method = "randomTick", at = @At(value = "INVOKE", target = RAIN))
    private boolean exile$tickRain(ServerLevel level, BlockState state, ServerLevel same, BlockPos pos, RandomSource random) {
        return Sky.rainingNear(level, pos);
    }

    @Redirect(method = "maybeFillCauldron", at = @At(value = "INVOKE", target = RAIN))
    private boolean exile$dripRain(ServerLevel level, BlockState state, ServerLevel same, BlockPos pos, float chance) {
        return Sky.rainingNear(level, pos);
    }

    @Redirect(method = "maybeFillCauldron", at = @At(value = "INVOKE", target = THUNDER))
    private boolean exile$dripThunder(ServerLevel level, BlockState state, ServerLevel same, BlockPos pos, float chance) {
        return Sky.thunderingNear(level, pos);
    }

    @Redirect(method = "growStalactiteOrStalagmiteIfPossible", at = @At(value = "INVOKE", target = RAIN))
    private static boolean exile$growRain(ServerLevel level, BlockState state, ServerLevel same, BlockPos pos, RandomSource random) {
        return Sky.rainingNear(level, pos);
    }

    @Redirect(method = "growStalactiteOrStalagmiteIfPossible", at = @At(value = "INVOKE", target = THUNDER))
    private static boolean exile$growThunder(ServerLevel level, BlockState state, ServerLevel same, BlockPos pos, RandomSource random) {
        return Sky.thunderingNear(level, pos);
    }
}
