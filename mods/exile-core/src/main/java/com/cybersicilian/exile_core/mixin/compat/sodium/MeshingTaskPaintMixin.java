package com.cybersicilian.exile_core.mixin.compat.sodium;

import com.cybersicilian.exile_core.paint.client.PaintView;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The Ghost Coat in Sodium's mesher (#1554): a hidden Ghost block's model is skipped and it is not opaque for cave
 * culling; {@link OcclusionCachePaintMixin} draws the neighbours' faces it would have hidden. Its fluid (if
 * waterlogged) and its block entity still go their own ways (the block entity path hides it there).
 */
@Mixin(ChunkBuilderMeshingTask.class)
abstract class MeshingTaskPaintMixin {
    private static final String EXECUTE = "execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;"
            + "Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)"
            + "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;";

    @WrapWithCondition(method = EXECUTE, at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/"
            + "pipeline/BlockRenderer;renderModel(Lnet/minecraft/client/resources/model/BakedModel;"
            + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)V"))
    private boolean exile$ghostModel(BlockRenderer renderer, BakedModel model, BlockState state, BlockPos pos, BlockPos origin) {
        return !PaintView.hiddenAt(pos.asLong());
    }

    @WrapWithCondition(method = EXECUTE, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/VisGraph;setOpaque(Lnet/minecraft/core/BlockPos;)V"))
    private boolean exile$ghostSeeThrough(VisGraph graph, BlockPos pos) {
        return !PaintView.hiddenAt(pos.asLong());
    }
}
