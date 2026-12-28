package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.client.perf.ExactFloats;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A vertex array often uses the same decimal UV and coordinate values thousands of times. */
@Mixin(targets = "com.crist.celestech.cliente.comun.MallasMaquina", remap = false)
abstract class CompactVertexMixin {
    @Redirect(method = "leerFloats", require = 0, allow = 1,
            at = @At(value = "INVOKE", target = "Ljava/lang/Float;parseFloat(Ljava/lang/String;)F"))
    private static float exile$vertexNumber(String text, @Share("vertices") LocalRef<ExactFloats> local) {
        ExactFloats values = local.get();
        if (values == null) {
            values = new ExactFloats();
            local.set(values);
        }
        return values.parse(text);
    }
}
