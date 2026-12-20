package com.cybersicilian.exile.compat.mixin.celestech;

import com.crist.celestech.cliente.cielo.CatalogoEstelar;
import com.cybersicilian.exile.compat.celestech.MagnitudeIndex;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** CelesTech 0.1.10 rejects stars above the limiting magnitude plus 3.2 before drawing.
 * Skip only the suffix where every star fails that same test, including during zoom and twilight. */
@Mixin(targets = "com.crist.celestech.cliente.cielo.CampoEstelar", remap = false)
abstract class StarLimitMixin {
    @Unique private static CatalogoEstelar exile$stars;
    @Unique private static MagnitudeIndex exile$magnitudes;
    @Unique private static int exile$count;

    @WrapOperation(method = "estrellas", at = @At(value = "INVOKE",
            target = "Lcom/crist/celestech/cliente/cielo/CatalogoEstelar;cantidad()I"), require = 0)
    private static int exile$visiblePrefix(CatalogoEstelar stars, Operation<Integer> count,
                                          @Local(argsOnly = true, index = 5) float limit) {
        int size = count.call(stars);
        if (stars != exile$stars || size != exile$count) {
            exile$magnitudes = new MagnitudeIndex(size, stars::magnitud);
            exile$stars = stars;
            exile$count = size;
        }
        return exile$magnitudes.limit(limit + 3.2F);
    }
}
