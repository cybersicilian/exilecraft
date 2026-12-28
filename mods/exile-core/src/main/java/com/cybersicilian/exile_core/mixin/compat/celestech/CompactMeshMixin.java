package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.client.perf.PackedMeshes;
import com.google.gson.stream.JsonReader;
import java.lang.invoke.MethodHandles;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Snapshot just the newly parsed vertex records. The parser, asset validation and reload still run. */
@Mixin(targets = "com.crist.celestech.cliente.comun.MallasMaquina", remap = false)
abstract class CompactMeshMixin {
    @Inject(method = "leerHuesosEnFlujo", at = @At("RETURN"), cancellable = true, require = 0, allow = 1)
    private static void exile$packVertices(String namespace, JsonReader reader,
            CallbackInfoReturnable<Map<String, Object[]>> out) {
        var original = out.getReturnValue();
        var packed = PackedMeshes.pack(MethodHandles.lookup(), original);
        if (packed != original) out.setReturnValue(packed);
    }
}
