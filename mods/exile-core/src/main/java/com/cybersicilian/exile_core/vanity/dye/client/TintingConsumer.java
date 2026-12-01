package com.cybersicilian.exile_core.vanity.dye.client;

import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Passes vertices through, recolouring each from its dye ({@link DyedBuffers#colourAt}). For the dye shader's vertex
 * looks the dye colour replaces the vertex colour, scaled by that colour's lightness (so a dark leather or a banner's
 * dark pattern stays darker); under a shader pack it multiplies the vertex colour, as vanilla tints leather.
 */
final class TintingConsumer implements VertexConsumer {
    private final VertexConsumer out;
    private final DyedBuffers dye;
    private final boolean multiply;
    private float x, y, z;

    TintingConsumer(VertexConsumer out, DyedBuffers dye, boolean multiply) {
        this.out = out;
        this.dye = dye;
        this.multiply = multiply;
    }

    private int recolour(int argb) {
        int c = dye.colourAt(x, y, z);
        int r = argb >> 16 & 0xFF, g = argb >> 8 & 0xFF, b = argb & 0xFF;
        int cr = c >> 16 & 0xFF, cg = c >> 8 & 0xFF, cb = c & 0xFF;
        if (multiply) return argb & 0xFF000000 | (r * cr / 255) << 16 | (g * cg / 255) << 8 | b * cb / 255;
        float k = 0.25f + 0.75f * (0.299f * r + 0.587f * g + 0.114f * b) / 255f;
        return argb & 0xFF000000 | (int) (cr * k) << 16 | (int) (cg * k) << 8 | (int) (cb * k);
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
        out.addVertex(x, y, z);
        return this;
    }

    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        this.x = x;
        this.y = y;
        this.z = z;
        out.addVertex(x, y, z, recolour(color), u, v, overlay, light, nx, ny, nz);
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        out.setColor(recolour(a << 24 | r << 16 | g << 8 | b));
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        out.setUv(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        out.setUv1(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        out.setUv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(float nx, float ny, float nz) {
        out.setNormal(nx, ny, nz);
        return this;
    }
}
