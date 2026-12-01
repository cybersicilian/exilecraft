package com.cybersicilian.exile.compat.mixin.cosmonautics;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create Cosmonautics redraws its 64x64 star plasma texture (the sun in the overworld sky) every game tick, with about
 * 90,000 domain-warped Perlin noise samples on the render thread each time: 22% of the render thread in the 30 Nov
 * smoothness run, all of it in {@code SkyHandler$StarNoise}. The texture is keyed on the game time, so reading that
 * time in steps of {@link #STEP} ticks redraws it five times a second instead of twenty, at the same animation speed.
 * The plasma is already drawn in 12 flat bands, so the coarser steps hardly show.
 */
@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.client.SkyHandler", remap = false)
public abstract class StarPlasmaRateMixin {
    /** Game ticks per redraw of the star plasma. */
    private static final long STEP = 4L;

    @ModifyExpressionValue(method = "ensureStarPlasmaTexture", remap = false, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getGameTime()J"))
    private static long exile_compat$plasmaStep(long gameTime) {
        return gameTime - Math.floorMod(gameTime, STEP);
    }
}
