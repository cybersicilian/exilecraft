package com.cybersicilian.exile.compat.mixin.viaromana;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No fast travel from Via Romana's signposts (Ian, 2026-12-05: "roads for Via Romana shouldn't allow fast travel with
 * the sign; it should allow the skyrim-esque cart mechanic"). Using a linked sign no longer asks for its destinations;
 * the use goes on as any sign's, so a town's road signpost opens Exile Commons' coach board instead
 * ({@code world/Coaches}). Roads are still charted, drawn on Via Romana's map and walked faster.
 */
@Pseudo
@Mixin(targets = "net.rasanovum.viaromana.core.SignInteract", remap = false)
public abstract class SignWarpOffMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true, remap = false)
    private static void exile_compat$noSignWarp(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
