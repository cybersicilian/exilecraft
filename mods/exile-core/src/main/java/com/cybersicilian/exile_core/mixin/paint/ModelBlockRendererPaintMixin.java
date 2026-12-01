package com.cybersicilian.exile_core.mixin.paint;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.client.PaintVertexConsumer;
import com.cybersicilian.exile_core.paint.client.PaintView;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Paint in the vanilla mesher (#1554): every quad of a block goes through {@code putQuadData} with its position, after
 * the baked model gave it, so models are never wrapped (connected textures, FramedBlocks, Chisels & Bits keep their own
 * model classes). A painted block's quads go to a tinting consumer ({@link PaintVertexConsumer}); only chunk meshing
 * ({@link RenderChunkRegion}) is painted, never a falling block, a Ponder scene or a contraption's virtual world.
 */
@Mixin(ModelBlockRenderer.class)
abstract class ModelBlockRendererPaintMixin {
    @Unique
    private static final ThreadLocal<PaintVertexConsumer> EXILE$TINT = ThreadLocal.withInitial(PaintVertexConsumer::new);

    @ModifyVariable(method = "putQuadData", at = @At("HEAD"), argsOnly = true)
    private VertexConsumer exile$paint(VertexConsumer consumer, @Local(argsOnly = true) BlockAndTintGetter level,
                                       @Local(argsOnly = true) BlockPos pos) {
        if (!PaintView.any() || !(level instanceof RenderChunkRegion)) return consumer;
        int paint = PaintView.at(pos);
        return paint == Paint.NONE ? consumer : EXILE$TINT.get().wrap(consumer, paint);
    }
}
