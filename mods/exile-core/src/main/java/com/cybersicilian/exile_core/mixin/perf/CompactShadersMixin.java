package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.PerfProfiles;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Iris reads this before the first shader pipeline. Keep the saved shader choice intact. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.config.IrisConfig", remap = false)
abstract class CompactShadersMixin {
    @ModifyReturnValue(method = "areShadersEnabled()Z", at = @At("RETURN"), require = 0)
    private boolean exile$skipShaderPack(boolean enabled) {
        return enabled && !PerfProfiles.skipShaders();
    }
}
