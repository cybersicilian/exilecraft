package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.client.perf.PackedMeshes;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** The two CelesTech 0.601.2 GPU writers read vertices synchronously through escribir. */
@Mixin(targets = "com.crist.celestech.cliente.comun.MallasGpu", remap = false)
abstract class MachineUploadMixin {
    @WrapOperation(method = {"movil", "hacer"}, require = 2, allow = 2,
            at = @At(value = "INVOKE", target = "Lcom/crist/celestech/cliente/comun/MallasMaquina$Pieza;datos()[F"))
    private static float[] exile$upload(@Coerce Object piece, Operation<float[]> original) {
        if (piece instanceof PackedMeshes.Source source) {
            var vertices = source.exile$verticesForUpload();
            if (vertices != null) return vertices;
        }
        return original.call(piece);
    }
}
