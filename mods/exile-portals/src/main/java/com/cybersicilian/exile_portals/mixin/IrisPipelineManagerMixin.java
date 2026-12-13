package com.cybersicilian.exile_portals.mixin;

import com.cybersicilian.exile_portals.client.IrisPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Iris destroys every compiled pipeline on a dimension change; a crossing through a window keeps them (#1611,
 * {@link IrisPipelines}). Pseudo and not required: without Iris, or against an Iris whose manager is shaped otherwise,
 * nothing is applied and Iris rebuilds as before.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.PipelineManager", remap = false)
abstract class IrisPipelineManagerMixin {
    @Inject(method = "destroyPipeline", at = @At("HEAD"), cancellable = true, require = 0)
    private void exilePortals$keepAcrossWindows(CallbackInfo ci) {
        if (IrisPipelines.keep(this)) ci.cancel();
    }
}
