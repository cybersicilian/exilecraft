package com.cybersicilian.exile_core.mixin.compat.focus;

import com.cybersicilian.exile_core.hud.client.BossFocus;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "pigcart.particlerain.ParticleSpawner", remap = false)
abstract class WeatherMixin {
    @ModifyReturnValue(method = "getSkyParticleDensity", at = @At("RETURN"), require = 1, allow = 1)
    private static int exile$focus(int attempts, net.minecraft.client.multiplayer.ClientLevel level, float speed) {
        return level.isRaining() ? BossFocus.weather(attempts) : attempts;
    }
}
