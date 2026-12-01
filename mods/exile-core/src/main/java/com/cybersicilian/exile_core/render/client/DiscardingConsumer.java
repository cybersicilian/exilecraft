package com.cybersicilian.exile_core.render.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.model.BakedQuad;

/**
 * A vertex consumer that draws nothing: what is written to it is dropped. For a block that must not be drawn on a path
 * that gives no earlier place to skip it (the Ghost Coat on a moving Create contraption, docs/dyes.md § Paint).
 */
public enum DiscardingConsumer implements VertexConsumer {
    INSTANCE;

    @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
    @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
    @Override public VertexConsumer setUv(float u, float v) { return this; }
    @Override public VertexConsumer setUv1(int u, int v) { return this; }
    @Override public VertexConsumer setUv2(int u, int v) { return this; }
    @Override public VertexConsumer setNormal(float nx, float ny, float nz) { return this; }

    @Override
    public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green, float blue,
                            float alpha, int[] lightmap, int overlay, boolean readAlpha) {}
}
