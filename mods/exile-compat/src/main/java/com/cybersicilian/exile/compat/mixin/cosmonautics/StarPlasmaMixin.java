package com.cybersicilian.exile.compat.mixin.cosmonautics;

import com.cybersicilian.exile.compat.cosmonautics.StarPlasma;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create Cosmonautics redraws its 64x64 star plasma texture (the sun in the overworld sky) from about 90,000
 * domain-warped Perlin samples whenever the game time moves, on the render thread. Its first drawing, which makes and
 * registers the texture, stays the mod's own (at a time read in {@link StarPlasma#STEP}-tick steps); every later one
 * comes from {@link StarPlasma}, which draws the same picture on a background thread.
 */
@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.client.SkyHandler", remap = false)
public abstract class StarPlasmaMixin {
    @Shadow(remap = false)
    private static DynamicTexture STAR_PLASMA_TEXTURE_OBJ;

    @Inject(method = "ensureStarPlasmaTexture", remap = false, at = @At("HEAD"), cancellable = true)
    private static void exile_compat$drawElsewhere(CallbackInfo ci) {
        DynamicTexture texture = STAR_PLASMA_TEXTURE_OBJ;
        ClientLevel level = Minecraft.getInstance().level;
        if (texture != null && level != null) {
            StarPlasma.frame(texture, level.getGameTime());
            ci.cancel();
        }
    }

    @ModifyExpressionValue(method = "ensureStarPlasmaTexture", remap = false, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getGameTime()J"))
    private static long exile_compat$plasmaStep(long gameTime) {
        return StarPlasma.step(gameTime);
    }
}
