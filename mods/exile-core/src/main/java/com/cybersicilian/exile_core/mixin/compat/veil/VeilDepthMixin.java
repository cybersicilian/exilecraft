package com.cybersicilian.exile_core.mixin.compat.veil;

import com.cybersicilian.exile_core.client.perf.VeilLightDepth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "foundry.veil.api.client.render.framebuffer.AdvancedFbo$Builder", remap = false)
abstract class VeilDepthMixin {
    @ModifyArg(method = "setDepthRenderBuffer(II)Lfoundry/veil/api/client/render/framebuffer/AdvancedFbo$Builder;",
            at = @At(value = "INVOKE", target = "Lfoundry/veil/api/client/render/framebuffer/"
                    + "AdvancedFboRenderAttachment;<init>(IIIII)V"), index = 1, require = 1, allow = 1)
    private int exile$lightDepth(int format) {
        return VeilLightDepth.compatible(format);
    }
}
