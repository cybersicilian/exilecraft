package com.cybersicilian.exile_core.paint.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * The buffer source a painted block entity is drawn into: every buffer it hands out tints ({@link PaintVertexConsumer}).
 * Wraps whatever the dispatcher was given, Iris's block-entity wrapper included, so a renderer that draws through its
 * buffer source (vanilla's chests, signs, beds, banners; Create's parts with Flywheel off; GeckoLib) is painted.
 */
public record PaintBufferSource(MultiBufferSource inner, int paint) implements MultiBufferSource {
    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return new PaintVertexConsumer().wrap(inner.getBuffer(type), paint);
    }
}
