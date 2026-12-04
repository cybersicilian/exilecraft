package com.cybersicilian.exile.compat.mixin.minetorio;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MineTorio's minimap is gone (Ian, 2026-12-03): the Wilderness atlas and its minimap do the pack's mapping. Its HUD
 * layer draws nothing and its client tick, which did nothing but ask the server for the minimap's tiles round the
 * player, stops, so a saved "on" in MineTorio's minimap file can't bring it back. Its keys are cut
 * ({@link CutKeysMixin}). The radar's full map screen ({@code MapScreen}) is untouched: it asks for its own tiles.
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.client.MapView", remap = false)
public abstract class NoMinimapMixin {
    @Inject(method = "renderMinimap", remap = false, at = @At("HEAD"), cancellable = true)
    private static void exile_compat$noMinimap(CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "clientTick", remap = false, at = @At("HEAD"), cancellable = true)
    private static void exile_compat$noMinimapTiles(CallbackInfo ci) {
        ci.cancel();
    }
}
