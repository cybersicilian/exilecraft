package com.cybersicilian.exile_core.paint.client;

import com.cybersicilian.exile_core.paint.Paint;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.model.BakedQuad;

/**
 * A vertex consumer that draws everything through it painted: colour multiplied by the paint's tint, light raised to
 * full for the Glow Coat. Works for both ways vertices arrive: one at a time (block entity models, Create's
 * SuperByteBuffers) and whole baked quads ({@code putBulkData}, the vanilla mesher), which go to the inner consumer's
 * own bulk path with the tint folded into its colour. Mutable so a mesher thread can reuse one ({@link #wrap}).
 *
 * <p>Same idea as the armour dyes' buffer wrapper (#1535); the two should become one tinting consumer with a colour
 * function (a fixed tint here, a dye program there).
 */
public final class PaintVertexConsumer implements VertexConsumer {
    private VertexConsumer inner;
    private int paint;
    private final int[] light = new int[4];

    public PaintVertexConsumer wrap(VertexConsumer inner, int paint) {
        this.inner = inner;
        this.paint = paint;
        return this;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        inner.addVertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        int c = Paint.tint(a << 24 | r << 16 | g << 8 | b, paint);
        inner.setColor((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, a);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        inner.setUv(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        inner.setUv1(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        if (Paint.glow(paint)) inner.setLight(Paint.FULL_BRIGHT);
        else inner.setUv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        inner.setNormal(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer misc(com.mojang.blaze3d.vertex.VertexFormatElement element, int... rawData) {
        inner.misc(element, rawData);
        return this;
    }

    /** The one-call vertex (ModelPart, SuperByteBuffer): kept one call so the inner consumer's fast path stays. */
    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int packedLight,
                          float nx, float ny, float nz) {
        inner.addVertex(x, y, z, Paint.tint(color, paint), u, v, overlay,
                Paint.glow(paint) ? Paint.FULL_BRIGHT : packedLight, nx, ny, nz);
    }

    @Override
    public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green, float blue,
                            float alpha, int[] lightmap, int overlay, boolean readAlpha) {
        int[] lights = lightmap;
        if (Paint.glow(paint)) {
            java.util.Arrays.fill(light, Paint.FULL_BRIGHT);
            lights = light;
        }
        inner.putBulkData(pose, quad, brightness, red * Paint.factor(paint, 16), green * Paint.factor(paint, 8),
                blue * Paint.factor(paint, 0), alpha, lights, overlay, readAlpha);
    }
}
