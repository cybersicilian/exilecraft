package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import com.cybersicilian.exile_core.client.perf.MultipartIndex;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "malte0811.ferritecore.impl.Deduplicator$1", remap = false)
abstract class MultipartReloadMixin {
    @Inject(method = "apply(Lcom/mojang/datafixers/util/Unit;Lnet/minecraft/server/packs/resources/ResourceManager;"
            + "Lnet/minecraft/util/profiling/ProfilerFiller;)V", require = 1, allow = 1,
            at = @At(value = "FIELD", target = "Lmalte0811/ferritecore/impl/Deduplicator;"
                    + "KNOWN_MULTIPART_MODELS:Ljava/util/Map;"))
    private void exile$multipartReload(CallbackInfo ci) {
        MultipartIndex.reload();
    }
}
