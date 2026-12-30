package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.SpiritLens;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "io.github.mortuusars.exposure.client.capture.action.SetCameraEntityAction", remap = false)
abstract class SpiritCaptureMixin {
    @Inject(method = "beforeCapture", at = @At("RETURN"))
    private void exile$open(CallbackInfo ci) { SpiritLens.begin(); }

    @Inject(method = "afterCapture", at = @At("HEAD"))
    private void exile$close(CallbackInfo ci) { SpiritLens.end(); }
}
