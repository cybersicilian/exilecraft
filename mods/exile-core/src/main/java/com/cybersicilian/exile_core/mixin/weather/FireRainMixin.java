package com.cybersicilian.exile_core.mixin.weather;

import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fire asks "is it raining anywhere" before "is it raining next to me"; with local weather the first is always
 * worth asking, so rain under a storm puts fire out and keeps it from spreading, as vanilla rain does (#481).
 */
@Mixin(FireBlock.class)
abstract class FireRainMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;isRaining()Z"))
    private boolean exile$anyRain(ServerLevel level) {
        return Sky.local(level) || level.isRaining();
    }
}
