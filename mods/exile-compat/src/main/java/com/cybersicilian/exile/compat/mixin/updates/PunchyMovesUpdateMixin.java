package com.cybersicilian.exile.compat.mixin.updates;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skip the Modrinth query that feeds the Update Now toast. */
@Pseudo
@Mixin(targets = "punchymoves.client.update.UpdateNotification", remap = false)
public abstract class PunchyMovesUpdateMixin {
    @Inject(method = "initialize", at = @At("HEAD"), cancellable = true, remap = false)
    private static void exile_compat$packUpdatesOnly(CallbackInfo ci) {
        ci.cancel();
    }
}
