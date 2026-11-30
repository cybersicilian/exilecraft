package com.cybersicilian.exile_core.mixin.compat.weathering;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.ordana.immersive_weathering.blocks.rusty.Rustable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Rain rusts iron under a local storm (#650): the "is it raining" gate asks the sky over the block. */
@Mixin(value = Rustable.class, remap = false)
interface RustRainMixin {
    @Redirect(method = "tryWeather",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
    private boolean exile$rain(ServerLevel level, BlockState state, ServerLevel same, BlockPos pos, RandomSource random) {
        return Sky.rainingNear(level, pos);
    }
}
