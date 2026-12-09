package com.cybersicilian.exile.compat.mixin.minetorio;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MineTorio leaves no "body" block where a player dies (#1195): Gravestone keeps a dead player's things, one system for
 * one job (rule 1). MineTorio's death listener emptied the inventory and its power-suit pack into a body before the drops
 * were made, so Gravestone found nothing; it stops here, and the drops reach Gravestone untouched. No config key turns
 * the body off. Nothing else places it, so the block is never seen.
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.body.BodyBlockEntity", remap = false)
public abstract class NoBodyMixin {
    @Inject(method = "onDeath", remap = false, at = @At("HEAD"), cancellable = true)
    private static void exile_compat$noBody(CallbackInfo ci) {
        ci.cancel();
    }
}
