package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The other half of the void beyond the border (see VoidEdgeNoiseMixin): no structure starts and no features in a
 * chunk wholly outside it. A tree or building that starts inside may still reach a block or two over the edge.
 */
@Mixin(ChunkGenerator.class)
public abstract class VoidEdgeGeneratorMixin {
    private boolean exile$void(ChunkAccess chunk) {
        return ((ChunkGenerator) (Object) this).getBiomeSource() instanceof RingBiomeSource rings
                && rings.isVoidChunk(chunk.getPos().x, chunk.getPos().z);
    }

    @Inject(method = "createStructures", at = @At("HEAD"), cancellable = true)
    private void exile$voidStructures(RegistryAccess registries, ChunkGeneratorStructureState state,
                                      StructureManager structures, ChunkAccess chunk,
                                      StructureTemplateManager templates, CallbackInfo ci) {
        if (exile$void(chunk)) {
            ci.cancel();
        }
    }

    @Inject(method = "applyBiomeDecoration", at = @At("HEAD"), cancellable = true)
    private void exile$voidFeatures(WorldGenLevel level, ChunkAccess chunk, StructureManager structures,
                                    CallbackInfo ci) {
        if (exile$void(chunk)) {
            ci.cancel();
        }
    }
}
