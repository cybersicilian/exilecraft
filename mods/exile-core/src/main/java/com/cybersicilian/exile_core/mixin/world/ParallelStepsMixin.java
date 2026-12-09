package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.gen.ParallelSteps;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Structure starts, surface, carvers and features run on the worker pool instead of the worldgen queue, each holding
 * the chunks it writes ({@link ParallelSteps}, #1317). The step's future comes back unfinished, as noise's does, and the
 * chunk's generation task carries on when it completes; a failure there reaches GenerationChunkHolder's crash report.
 */
@Mixin(ChunkMap.class)
public abstract class ParallelStepsMixin {
    @WrapOperation(method = "applyStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/status/ChunkStep;apply(Lnet/minecraft/world/level/chunk/status/WorldGenContext;Lnet/minecraft/util/StaticCache2D;Lnet/minecraft/world/level/chunk/ChunkAccess;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<ChunkAccess> exile$offQueue(ChunkStep step, WorldGenContext context,
                                                         StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
                                                         Operation<CompletableFuture<ChunkAccess>> original) {
        if (!ParallelSteps.moves(step)) {
            return original.call(step, context, cache, chunk);
        }
        return ParallelSteps.submit(context.level(), step, chunk.getPos(), () -> original.call(step, context, cache, chunk));
    }
}
