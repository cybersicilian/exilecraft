package com.cybersicilian.exile.compat.mixin.celestech;

import com.cybersicilian.exile.compat.celestech.SkySprites;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bounds {@link SkySprites}' pool to one {@code DibujoCielo.sprites} call (#1362): every CelesTech sky layer builds its
 * sprites and draws them inside that call, so the next call may reuse the storage.
 */
@Mixin(targets = "com.crist.celestech.cliente.cielo.DibujoCielo", remap = false)
public abstract class SkySpritesFrameMixin {
    @Inject(method = "sprites(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), remap = false)
    private static void exile_compat$begin(CallbackInfo ci) {
        SkySprites.begin();
    }

    @Inject(method = "sprites(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Ljava/util/function/Consumer;)V",
            at = @At("RETURN"), remap = false)
    private static void exile_compat$end(CallbackInfo ci) {
        SkySprites.end();
    }
}
