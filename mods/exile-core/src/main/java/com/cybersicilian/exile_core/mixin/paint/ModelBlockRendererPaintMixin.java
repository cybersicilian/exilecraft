package com.cybersicilian.exile_core.mixin.paint;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.client.PaintBufferSource;
import com.cybersicilian.exile_core.paint.client.PaintView;
import com.cybersicilian.exile_core.render.client.DiscardingConsumer;
import com.cybersicilian.exile_core.render.client.TintingConsumer;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Paint in the vanilla mesher (#1554, #1555): every quad of a block goes through {@code putQuadData} with its position,
 * after the baked model gave it, so models are never wrapped (connected textures, FramedBlocks, Chisels & Bits keep
 * their own model classes). A painted block's quads go to a tinting consumer ({@link TintingConsumer}). Only chunk
 * meshing and a level that carries paint (a moving contraption's copy, {@code PaintView.in}) are painted, never a
 * Ponder scene; falling blocks and block entities are painted through their buffers instead.
 */
@Mixin(ModelBlockRenderer.class)
abstract class ModelBlockRendererPaintMixin {
    @Unique
    private static final ThreadLocal<TintingConsumer> EXILE$TINT = ThreadLocal.withInitial(TintingConsumer::new);

    @ModifyVariable(method = "putQuadData", at = @At("HEAD"), argsOnly = true)
    private VertexConsumer exile$paint(VertexConsumer consumer, @Local(argsOnly = true) BlockAndTintGetter level,
                                       @Local(argsOnly = true) BlockPos pos) {
        int paint = PaintView.in(level, pos);
        if (paint == Paint.NONE || consumer instanceof TintingConsumer) return consumer;
        // A hidden Ghost: terrain skips it before meshing; a contraption's copy has no such place, so its quads go nowhere.
        if (PaintView.hidden(paint)) return DiscardingConsumer.INSTANCE;
        return PaintBufferSource.tint(EXILE$TINT.get(), consumer, paint);
    }
}
