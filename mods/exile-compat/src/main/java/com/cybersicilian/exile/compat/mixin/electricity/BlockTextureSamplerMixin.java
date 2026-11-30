package com.cybersicilian.exile.compat.mixin.electricity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create: Advanced Electricity's camera texture sampler stays off. Shortly after joining a world it baked the model of
 * every block in the game (45 K in this pack) on the render thread in one tick, read each one's textures and uploaded
 * the colours to the server: a multi-second freeze after every join and every block model pinned in the heap for the
 * session (#1047). Without the table its camera draws each block in its map colour.
 */
@Pseudo
@Mixin(targets = "de.nightstudio.light_bulb_addon_create_crafts_and__addions.client.BlockTextureSampler", remap = false)
public abstract class BlockTextureSamplerMixin {
    @Inject(method = "onTick", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile_compat$noSampling(CallbackInfo ci) {
        ci.cancel();
    }
}
