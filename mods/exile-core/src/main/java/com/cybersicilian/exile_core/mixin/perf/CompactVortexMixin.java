package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.PerfProfiles;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create Submarine's optional Vortex effects build a second index of solid blocks for dynamic
 * lighting. Respect its startup switch in Standard, and skip renderer registration in Compact.
 * Leave config registration, Minecraft lighting and the submarine simulation alone.
 */
@Pseudo
@Mixin(targets = "com.maxenonyme.vortexengine.VortexEngine", remap = false)
abstract class CompactVortexMixin {
    @ModifyExpressionValue(method = {"init", "enabled"}, require = 0, allow = 2,
            at = @At(value = "INVOKE", target = "Lcom/maxenonyme/vortexengine/VortexStartup;enabled()Z"))
    private static boolean exile$allowVortexEffects(boolean enabled) {
        return enabled && !PerfProfiles.launchOption("vortex", PerfProfiles.compact());
    }
}
