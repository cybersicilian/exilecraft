package com.cybersicilian.exile.compat.mixin.viaromana;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The server's half of {@code SignWarpOffMixin}: a warp request a client sends anyway (a modified client, or the
 * command-only warp block) is dropped, so Via Romana never teleports anyone. Travel between towns is by coach
 * (Exile Commons {@code world/Coaches}).
 */
@Pseudo
@Mixin(targets = "net.rasanovum.viaromana.teleport.ServerTeleportHandler", remap = false)
public abstract class ServerWarpOffMixin {
    @Inject(method = "handleTeleportRequest", at = @At("HEAD"), cancellable = true, remap = false)
    private static void exile_compat$noWarp(CallbackInfo ci) {
        ci.cancel();
    }
}
