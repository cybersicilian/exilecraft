package com.cybersicilian.exile_core.paint.client;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.render.client.TintingConsumer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * The buffer source a painted block entity (or a falling block) is drawn into: every buffer it hands out multiplies by
 * the paint's colour and, with the Glow Coat, holds full light ({@link TintingConsumer}). Wraps whatever the dispatcher
 * was given, Iris's block-entity wrapper included, so a renderer that draws through its buffer source (vanilla's
 * chests, signs, beds, banners; Create's parts with Flywheel off; GeckoLib) is painted.
 */
public record PaintBufferSource(MultiBufferSource inner, int paint) implements MultiBufferSource {
    /** {@code buffers} painted with {@code paint}, or as they are when it has no colour and no glow. */
    public static MultiBufferSource of(MultiBufferSource buffers, int paint) {
        return Paint.hasColour(paint) || Paint.glow(paint) ? new PaintBufferSource(buffers, paint) : buffers;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) { return tint(new TintingConsumer(), inner.getBuffer(type), paint); }

    /** {@code consumer} wraps {@code out} to draw with {@code paint}. */
    public static TintingConsumer tint(TintingConsumer consumer, VertexConsumer out, int paint) {
        return consumer.multiply(out, Paint.hasColour(paint) ? Paint.rgb(paint) : 0xFFFFFF,
                Paint.glow(paint) ? Paint.FULL_BRIGHT : TintingConsumer.KEEP_LIGHT);
    }
}
