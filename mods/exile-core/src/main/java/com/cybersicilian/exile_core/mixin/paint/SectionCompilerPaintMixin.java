package com.cybersicilian.exile_core.mixin.paint;

import com.cybersicilian.exile_core.paint.client.PaintView;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.renderer.chunk.VisGraph;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The Ghost Coat in the vanilla mesher (#1554): a hidden Ghost block's model is not meshed and it does not count as
 * opaque for cave culling, so the world behind it shows. Its neighbours draw the faces it would have hidden
 * ({@link BlockFaceCullPaintMixin}).
 */
@Mixin(SectionCompiler.class)
abstract class SectionCompilerPaintMixin {
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;"
            + "Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)"
            + "Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";

    @WrapWithCondition(method = COMPILE, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;"
            + "renderBatched(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;"
            + "ZLnet/minecraft/util/RandomSource;Lnet/neoforged/neoforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V"))
    private boolean exile$ghostModel(BlockRenderDispatcher self, BlockState state, BlockPos pos, BlockAndTintGetter level, PoseStack pose,
                                     VertexConsumer consumer, boolean checkSides, RandomSource random, ModelData data, RenderType type) {
        return !PaintView.hiddenAt(pos.asLong());
    }

    @WrapWithCondition(method = COMPILE, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/VisGraph;setOpaque(Lnet/minecraft/core/BlockPos;)V"))
    private boolean exile$ghostSeeThrough(VisGraph graph, BlockPos pos) {
        return !PaintView.hiddenAt(pos.asLong());
    }
}
