package com.cybersicilian.exile_core.mixin.perf;

import net.neoforged.fml.loading.LoadingModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Sodium starts all 21 builders, even empty faces. Change the starting size only, preserving grow and cleanup. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers", remap = false)
abstract class SodiumScratchMixin {
    @Unique private static final int exile$initialVertices = exile$scratchBudget();

    @Unique
    private static int exile$scratchBudget() {
        if (!Boolean.parseBoolean(System.getProperty("exilecraft.optimize.chunkBuffers", "true"))) return 131072;
        var file = LoadingModList.get().getModFileById("sodium");
        if (file == null || file.getMods().stream().noneMatch(mod -> "sodium".equals(mod.getModId())
                && "0.8.13+mc1.21.1".equals(mod.getVersion().toString()))) return 131072;
        return Boolean.getBoolean("exilecraft.compact") ? 8192 : 16384;
    }

    @ModifyArg(method = "<init>", require = 0, allow = 1, index = 1, at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/builder/ChunkMeshBufferBuilder;"
                    + "<init>(Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexType;I)V"))
    private int exile$initialScratch(int vertices) {
        return vertices == 131072 ? exile$initialVertices : vertices;
    }
}
