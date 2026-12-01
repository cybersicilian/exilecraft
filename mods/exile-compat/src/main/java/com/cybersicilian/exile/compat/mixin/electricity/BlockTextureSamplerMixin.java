package com.cybersicilian.exile.compat.mixin.electricity;

import de.nightstudio.light_bulb_addon_create_crafts_and__addions.client.BlockTextureSampler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create: Advanced Electricity's whole-registry texture sampler stays off. Shortly after joining a world it baked the
 * model of every block in the game (45 K in this pack) on the render thread in one tick, read each one's textures and
 * uploaded the colours to the server: a multi-second freeze after every join and every block model pinned in the heap
 * for the session (#1047). The camera's textures are sampled lazily instead, only for the blocks it sees
 * ({@code electricity.CameraTextures}, #1265).
 */
@Mixin(value = BlockTextureSampler.class, remap = false)
public abstract class BlockTextureSamplerMixin {
    @Inject(method = "onTick", at = @At("HEAD"), cancellable = true, require = 0)
    private static void exile_compat$noSampling(CallbackInfo ci) {
        ci.cancel();
    }
}
