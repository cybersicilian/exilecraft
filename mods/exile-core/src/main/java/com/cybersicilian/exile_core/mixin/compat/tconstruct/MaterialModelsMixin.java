package com.cybersicilian.exile_core.mixin.compat.tconstruct;

import com.cybersicilian.exile_core.client.perf.RecentValues;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Trial for NeoTinkers 1.33. Each part's private cache only implements computeIfAbsent
 * from resolve(). Retain a bounded working set and let the original baker handle misses.
 * A resource reload still creates an entirely new handler. Never evict stacks or recipes.
 */
@Pseudo
@Mixin(targets = "slimeknights.tconstruct.library.client.model.tools.MaterialModel$MaterialOverrideHandler", remap = false)
abstract class MaterialModelsMixin {
    @Shadow @Final @Mutable private Map<?, ?> cache;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0, allow = 1)
    private void exile$limitMaterialModels(CallbackInfo ci) {
        if (cache != null && cache.getClass() == ConcurrentHashMap.class && cache.isEmpty())
            cache = new RecentValues<>(64);
    }
}
