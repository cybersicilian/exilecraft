package com.cybersicilian.exile_core.mixin.perf;

import com.cybersicilian.exile_core.client.perf.PerfProfiles;
import java.util.Set;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * AzureLib's two caches also parse GeckoLib JSON. These three namespaces use GeckoLib exclusively.
 * Register before the first scan. AzureLib retains its own assets, including Mobs of Mythology.
 */
@Pseudo
@Mixin(targets = "mod.azure.azurelib.common.cache.AzResourceCache", remap = false)
abstract class CompactGeometryMixin {
    @Shadow @Final private static Set<String> EXCLUDED_NAMESPACES;

    @Inject(method = "<clinit>", at = @At("RETURN"), require = 0)
    private static void exile$keepSingleGeometryCache(CallbackInfo ci) {
        if (PerfProfiles.compact()) EXCLUDED_NAMESPACES.addAll(Set.of("exile_frontier", "celestech", "superbwarfare"));
    }
}
