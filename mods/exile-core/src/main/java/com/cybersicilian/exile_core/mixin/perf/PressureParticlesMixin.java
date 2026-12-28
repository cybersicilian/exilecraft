package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.CompactPacing;
import com.cybersicilian.exile_core.client.perf.PerfClient;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leave forced effects and custom renderers to their owners. */
@Mixin(LevelRenderer.class)
abstract class PressureParticlesMixin {
    @ModifyReturnValue(method = "calculateParticleLevel", at = @At("RETURN"), require = 1)
    private ParticleStatus exile$particleBudget(ParticleStatus level) {
        if (level == ParticleStatus.MINIMAL || !PerfClient.reduceParticles()) return level;
        CompactPacing.limitedParticle();
        return ParticleStatus.MINIMAL;
    }
}
