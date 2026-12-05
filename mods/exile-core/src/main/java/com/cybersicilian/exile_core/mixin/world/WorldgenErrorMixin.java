package com.cybersicilian.exile_core.mixin.world;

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
 * A chunk step that dies of an Error (a class that can't load, a missing linked mod) crashes with a report, as one that
 * throws an Exception does. Vanilla catches only Exceptions here: an Error was logged once, the chunk never finished,
 * and the server thread waited on it for good behind the loading screen.
 */
@Mixin(ChunkMap.class)
public abstract class WorldgenErrorMixin {
    @WrapOperation(method = "applyStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/status/ChunkStep;apply(Lnet/minecraft/world/level/chunk/status/WorldGenContext;Lnet/minecraft/util/StaticCache2D;Lnet/minecraft/world/level/chunk/ChunkAccess;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<ChunkAccess> exile$crashOnError(ChunkStep step, WorldGenContext context,
                                                              StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
                                                              Operation<CompletableFuture<ChunkAccess>> original) {
        try {
            return original.call(step, context, cache, chunk);
        } catch (Error e) {
            throw new IllegalStateException("A chunk step failed: " + step.targetStatus().getName(), e);
        }
    }
}
