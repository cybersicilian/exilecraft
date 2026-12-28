package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.PerfProfiles;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** IntegratedServer reads raw options every tick, bypassing Options.getEffectiveRenderDistance. */
@Mixin(value = IntegratedServer.class, remap = false)
abstract class LocalDistanceMixin {
    @ModifyExpressionValue(method = "tickServer", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I", ordinal = 0))
    private int exile$view(int chunks) {
        return Math.max(2, PerfProfiles.capDistance(chunks));
    }

    @ModifyExpressionValue(method = "tickServer", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I", ordinal = 1))
    private int exile$simulation(int chunks) {
        return Math.max(2, Math.min(chunks, PerfProfiles.get().compactProfile().simulationDistance()));
    }
}
