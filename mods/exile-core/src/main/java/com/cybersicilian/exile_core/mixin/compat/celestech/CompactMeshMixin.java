package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.client.perf.PackedMeshes;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** CelesTech 0.601.2 reads the post-split arrays only through datos() and normales().
 * Keep the actual package-private record and its row stable for MallasGpu's identity keys. */
@Mixin(targets = "com.crist.celestech.cliente.comun.MallasMaquina$Pieza", remap = false)
abstract class CompactMeshMixin implements PackedMeshes.Source {
    @Override public float[] exile$verticesForUpload() {
        return exile$vertices == null ? null : exile$vertices.upload();
    }

    @Unique private PackedMeshes exile$vertices;
    @Unique private PackedMeshes exile$normals;

    // After the delegating constructor has computed normals. A distinct, empty array
    // preserves identity-based record equality without retaining the original buffer.
    @ModifyVariable(method = "<init>(Lnet/minecraft/resources/ResourceLocation;[F[I[F[F)V",
            at = @At("LOAD"), argsOnly = true, index = 2, require = 1, allow = 1)
    private float[] exile$store(float[] data) {
        exile$vertices = PackedMeshes.pack(data, 9);
        return exile$vertices == null ? data : new float[0];
    }

    @ModifyReturnValue(method = "datos", at = @At("RETURN"), require = 1, allow = 1)
    private float[] exile$read(float[] data) {
        return exile$vertices == null ? data : exile$vertices.read();
    }

    @ModifyVariable(method = "<init>(Lnet/minecraft/resources/ResourceLocation;[F[I[F[F)V",
            at = @At("LOAD"), argsOnly = true, index = 5, require = 1, allow = 1)
    private float[] exile$storeNormals(float[] data) {
        exile$normals = PackedMeshes.pack(data, 3);
        return exile$normals == null ? data : new float[0];
    }

    @ModifyReturnValue(method = "normales", at = @At("RETURN"), require = 1, allow = 1)
    private float[] exile$readNormals(float[] data) {
        return exile$normals == null ? data : exile$normals.read();
    }
}
