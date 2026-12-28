package com.cybersicilian.exile.compat.mixin.updates;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The startup screen preference alone still permits the menu badge and online check. */
@Pseudo
@Mixin(targets = "com.maxenonyme.createsubmarine.submarine.system.UpdateChecker", remap = false)
public abstract class DeepSeasUpdateMixin {
    @Inject(method = "check", at = @At("HEAD"), cancellable = true, remap = false)
    private static void exile_compat$packUpdatesOnly(CallbackInfo ci) {
        ci.cancel();
    }
}
