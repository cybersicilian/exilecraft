package com.cybersicilian.exile_core.mixin.compat.weathering;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.ordana.immersive_weathering.util.TemperatureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A desert's sandstorm is the storm over it (#650): Immersive Weathering's sand layers and sandy blocks follow it. */
@Mixin(value = TemperatureManager.class, remap = false)
abstract class SandstormRainMixin {
    @Redirect(method = "hasSandstorm", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
    private static boolean exile$storm(ServerLevel level, ServerLevel same, BlockPos pos) {
        return Sky.rainingNear(level, pos);
    }
}
