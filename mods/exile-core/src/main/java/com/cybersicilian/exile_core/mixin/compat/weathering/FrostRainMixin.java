package com.cybersicilian.exile_core.mixin.compat.weathering;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.ordana.immersive_weathering.blocks.frosted.Frosty;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Frost melts in the rain of a local storm, not of vanilla's world-wide weather (#650). */
@Mixin(value = Frosty.class, remap = false)
interface FrostRainMixin {
    @Redirect(method = "tryUnFrost",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
    private boolean exile$rain(ServerLevel level, BlockState state, ServerLevel same, BlockPos pos) {
        return Sky.rainingNear(level, pos);
    }
}
