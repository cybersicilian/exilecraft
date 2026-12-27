package com.cybersicilian.exile.compat.mixin.updates;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Older Iris player settings can predate the pack default. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.UpdateChecker", remap = false)
public abstract class IrisUpdateMixin {
    @Inject(method = "checkForUpdates", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_compat$packUpdatesOnly(CallbackInfo ci) {
        ci.cancel();
    }
}
