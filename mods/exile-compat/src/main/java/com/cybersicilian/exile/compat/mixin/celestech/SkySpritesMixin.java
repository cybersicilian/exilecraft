package com.cybersicilian.exile.compat.mixin.celestech;

import com.crist.celestech.cliente.cielo.TexturasCielo;
import com.cybersicilian.exile.compat.celestech.SkySprites;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * CelesTech's per-frame sprite list builds its quads in {@link SkySprites}' reused storage (#1362). {@code poner} and
 * {@code anadir} are CelesTech 0.1.10's own, line for line, with scratch vectors, pooled quads and reused lists in place
 * of new ones, so every quad carries the same floats. Off the pool (see {@link SkySprites#pooling}) CelesTech's own
 * code runs.
 */
@Mixin(targets = "com.crist.celestech.cliente.cielo.DibujoCielo$Sprites", remap = false)
public abstract class SkySpritesMixin {
    @Shadow(remap = false)
    @Final
    private List<Map<TexturasCielo.Clave, List<float[]>>> capas;

    @Shadow(remap = false)
    private float curva;

    @Shadow(remap = false)
    private boolean compensar;

    @Inject(method = "poner(Lcom/crist/celestech/cliente/cielo/TexturasCielo$Clave;Lnet/minecraft/world/phys/Vec3;FFFFFIF)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_compat$place(TexturasCielo.Clave key, Vec3 direction, float shiftX, float shiftY, float size,
            float aspect, float spin, int colour, float alpha, CallbackInfo ci) {
        if (!SkySprites.pooling()) return;
        ci.cancel();
        if (alpha <= 0.003F || size <= 0.0F) return;
        SkySprites.corners(direction, shiftX, shiftY, size, aspect, spin);
        exile_compat$add(key, SkySprites.xyz(), SkySprites.uv(), colour, alpha);
    }

    @Inject(method = "anadir", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_compat$addPooled(TexturasCielo.Clave key, float[] xyz, float[] uv, int colour, float alpha,
            CallbackInfo ci) {
        if (!SkySprites.pooling()) return;
        ci.cancel();
        exile_compat$add(key, xyz, uv, colour, alpha);
    }

    /** CelesTech's {@code anadir}: one quad, stacked once more for each whole unit of alpha past one unless opaque. */
    @Unique
    private void exile_compat$add(TexturasCielo.Clave key, float[] xyz, float[] uv, int colour, float alpha) {
        float red = (float) (colour >> 16 & 255) / 255.0F;
        float green = (float) (colour >> 8 & 255) / 255.0F;
        float blue = (float) (colour & 255) / 255.0F;
        boolean opaque = ((TexturaAccess) (Object) key.t()).exile_compat$opaca();
        for (float left = alpha; left > 0.003F; left -= 1.0F) {
            float[] quad = SkySprites.quad();
            for (int i = 0; i < 4; i++) {
                quad[i * 5] = xyz[i * 3];
                quad[i * 5 + 1] = xyz[i * 3 + 1];
                quad[i * 5 + 2] = xyz[i * 3 + 2];
                quad[i * 5 + 3] = uv[i * 2];
                quad[i * 5 + 4] = uv[i * 2 + 1];
            }
            quad[20] = red;
            quad[21] = green;
            quad[22] = blue;
            quad[23] = curva == 1.0F || left >= 1.0F ? Math.min(1.0F, left) : (float) Math.pow(left, curva);
            quad[24] = compensar ? 1.0F : 0.0F;
            capas.getLast().computeIfAbsent(key, SkySprites::list).add(quad);
            if (opaque) break;
        }
    }
}
