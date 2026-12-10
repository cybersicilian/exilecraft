package com.cybersicilian.exile.compat.mixin.alexsmobs;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Devils Hole pupfish of Alex's Mobs is cut (Ian, 2026-12-07: "let's get rid of the pupfish altogether", #1727):
 * it never spawns ({@code alexsmobs/neoforge/biome_modifier/no_pupfish.json}) and its locator is cut in the ledger. Its
 * one-pool rule still had the server look for a pupfish chunk, sampling whole noise columns on the server thread
 * ({@code tickPupfish -> searchForPupfishChunk -> getWaterHeight}), which on the globe's noise can hold a tick. The
 * search no longer runs; with no chunk chosen, {@code isInPupfishChunk} answers false.
 */
@Pseudo
@Mixin(targets = "com.github.alexthe666.alexsmobs.world.AMWorldData", remap = false)
public abstract class NoPupfishSearchMixin {
    @Inject(method = "tickPupfish()V", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_compat$noPupfishSearch(CallbackInfo ci) {
        ci.cancel();
    }
}
