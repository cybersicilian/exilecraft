package com.cybersicilian.exile.compat.mixin.updates;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep even pre-existing DH settings from enabling a prompt or a silent replacement. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.jar.updater.SelfUpdater", remap = false)
public abstract class DistantHorizonsUpdateMixin {
    @Inject(method = {"onStart", "updateMod", "updateStableMod", "updateNightlyMod"}, at = @At("HEAD"), cancellable = true, remap = false)
    private static void exile_compat$packUpdatesOnly(CallbackInfoReturnable<Boolean> ci) {
        ci.setReturnValue(false);
    }
}
