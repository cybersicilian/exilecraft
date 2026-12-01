package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.rings.VoidCut;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The void beyond the disc's edge (rings/overworld.json void_beyond_border): a chunk wholly outside it gets no
 * terrain, fluid, surface, caves or first mobs, so the world ends in open sky; in a chunk the edge runs through, the
 * columns past it are emptied as soon as the noise has filled them (VoidCut), so the edge is a true circle. Only the
 * overworld's ring source answers yes, so other dimensions and worlds without rings generate as before.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class VoidEdgeNoiseMixin {
    private boolean exile$void(ChunkPos pos) {
        return ((ChunkGenerator) (Object) this).getBiomeSource() instanceof RingBiomeSource rings
                && rings.isVoidChunk(pos.x, pos.z);
    }

    @Inject(method = "fillFromNoise", at = @At("HEAD"), cancellable = true)
    private void exile$voidNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk,
                                 CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir) {
        if (exile$void(chunk.getPos())) {
            cir.setReturnValue(CompletableFuture.completedFuture(chunk));
        }
    }

    @Inject(method = "fillFromNoise", at = @At("RETURN"), cancellable = true)
    private void exile$cutNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk,
                                CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir) {
        if (((ChunkGenerator) (Object) this).getBiomeSource() instanceof RingBiomeSource rings
                && rings.isCutChunk(chunk.getPos().x, chunk.getPos().z)) {
            cir.setReturnValue(cir.getReturnValue().thenApply(filled -> VoidCut.empty(filled, rings)));
        }
    }

    @Inject(method = "buildSurface", at = @At("HEAD"), cancellable = true)
    private void exile$voidSurface(WorldGenRegion level, StructureManager structures, RandomState random,
                                   ChunkAccess chunk, CallbackInfo ci) {
        if (exile$void(chunk.getPos())) {
            ci.cancel();
        }
    }

    @Inject(method = "applyCarvers", at = @At("HEAD"), cancellable = true)
    private void exile$voidCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomes,
                                   StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step,
                                   CallbackInfo ci) {
        if (exile$void(chunk.getPos())) {
            ci.cancel();
        }
    }

    @Inject(method = "spawnOriginalMobs", at = @At("HEAD"), cancellable = true)
    private void exile$voidMobs(WorldGenRegion level, CallbackInfo ci) {
        if (exile$void(level.getCenter())) {
            ci.cancel();
        }
    }
}
