package com.cybersicilian.exile_core.mixin.compat.watut;

import com.cybersicilian.exile_core.client.perf.CaptureTarget;
import com.mojang.blaze3d.pipeline.MainTarget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** WATUT 1.21.0-1.2.7. The second MainTarget is the scaled image used for readback. */
@Mixin(targets = "com.corosus.watut.client.screen.ScreenParticleRenderer", remap = false)
abstract class CaptureTargetMixin {
    @Redirect(method = "setup", require = 1, allow = 1, at = @At(value = "NEW", ordinal = 0,
            target = "(II)Lcom/mojang/blaze3d/pipeline/MainTarget;"))
    private MainTarget exile$capture(int width, int height) {
        return new CaptureTarget(width, height);
    }

    @Redirect(method = "bind", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/MainTarget;bindWrite(Z)V"))
    private void exile$bind(MainTarget target, boolean viewport) {
        if (target instanceof CaptureTarget capture) capture.prepare();
        target.bindWrite(viewport);
    }
}
