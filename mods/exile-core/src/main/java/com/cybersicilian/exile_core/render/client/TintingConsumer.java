package com.cybersicilian.exile_core.render.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.util.Arrays;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.util.FastColor;
import org.lwjgl.system.MemoryUtil;

/**
 * One vertex consumer for everything drawn recoloured: paint on blocks (docs/dyes.md § Paint) and dyes on what you wear
 * (§ Drawing). Each vertex's colour goes through a {@link Recolour} (given the colour and where the vertex is drawn), and
 * the light can be held at one value (the Glow Coat's full brightness). It covers every way vertices arrive: one call
 * at a time (block entity models, Create's SuperByteBuffers), whole baked quads ({@code putBulkData}, the meshers) and,
 * with Sodium, raw vertex memory ({@link #tintRaw}, through {@code mixin/compat/sodium/TintingConsumerSodiumMixin}), so
 * the wrapped consumer keeps its fast path.
 *
 * <p>A constant multiply ({@link #multiply}) folds into a baked quad's colour factors, so a quad stays one bulk call to
 * the wrapped consumer; a per-vertex recolour ({@link #recolour}) takes the quad apart vertex by vertex. Mutable, so a
 * mesher thread can reuse one.
 */
public final class TintingConsumer implements VertexConsumer {
    /** No light override: vertices keep their own light. */
    public static final int KEEP_LIGHT = -1;

    /** A vertex's new colour (ARGB) from its colour and where it is drawn (the position the consumer was given). */
    @FunctionalInterface
    public interface Recolour {
        int apply(int argb, float x, float y, float z);
    }

    private VertexConsumer inner;
    private Recolour recolour;
    private int rgb = 0xFFFFFF;
    private int light = KEEP_LIGHT;
    private float x, y, z;
    private final int[] lights = new int[4];

    /** Multiplies every vertex's colour by {@code rgb} (0xRRGGBB) and holds the light at {@code light} (or {@link #KEEP_LIGHT}). */
    public TintingConsumer multiply(VertexConsumer inner, int rgb, int light) {
        this.inner = inner;
        this.recolour = null;
        this.rgb = rgb & 0xFFFFFF;
        this.light = light;
        return this;
    }

    /** Recolours every vertex through {@code recolour} and holds the light at {@code light} (or {@link #KEEP_LIGHT}). */
    public TintingConsumer recolour(VertexConsumer inner, Recolour recolour, int light) {
        this.inner = inner;
        this.recolour = recolour;
        this.light = light;
        return this;
    }

    public VertexConsumer inner() { return inner; }

    /** Channel-wise multiply of an ARGB colour by an RGB one; alpha kept. */
    public static int multiply(int argb, int rgb) { return FastColor.ARGB32.multiply(argb, 0xFF000000 | rgb); }

    private int colour(int argb) {
        return recolour == null ? multiply(argb, rgb) : recolour.apply(argb, x, y, z);
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
        inner.addVertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        inner.setColor(colour(a << 24 | r << 16 | g << 8 | b));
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
        if (light == KEEP_LIGHT) inner.setUv2(u, v);
        else inner.setUv2(light & 0xFFFF, light >>> 16);
        return this;
    }

    @Override
    public VertexConsumer setNormal(float nx, float ny, float nz) {
        inner.setNormal(nx, ny, nz);
        return this;
    }

    @Override
    public VertexConsumer misc(VertexFormatElement element, int... rawData) {
        inner.misc(element, rawData);
        return this;
    }

    /** The one-call vertex (ModelPart, SuperByteBuffer): kept one call so the wrapped consumer's fast path stays. */
    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int packedLight,
                          float nx, float ny, float nz) {
        this.x = x;
        this.y = y;
        this.z = z;
        inner.addVertex(x, y, z, colour(color), u, v, overlay, light == KEEP_LIGHT ? packedLight : light, nx, ny, nz);
    }

    /** A baked quad: a multiply folds into its colour factors (one bulk call on); a recolour goes vertex by vertex. */
    @Override
    public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green, float blue,
                            float alpha, int[] lightmap, int overlay, boolean readAlpha) {
        if (recolour != null) {
            VertexConsumer.super.putBulkData(pose, quad, brightness, red, green, blue, alpha, lightmap, overlay, readAlpha);
            return;
        }
        int[] held = lightmap;
        if (light != KEEP_LIGHT) {
            Arrays.fill(lights, light);
            held = lights;
        }
        inner.putBulkData(pose, quad, brightness, red * ((rgb >> 16) & 0xFF) / 255f, green * ((rgb >> 8) & 0xFF) / 255f,
                blue * (rgb & 0xFF) / 255f, alpha, held, overlay, readAlpha);
    }

    /**
     * Recolours (and relights) {@code count} vertices already written in {@code format} at {@code ptr}, in place: Sodium's
     * raw path, before the vertices go on to the wrapped consumer. Colour is stored as RGBA bytes, light as two shorts.
     */
    public void tintRaw(long ptr, int count, VertexFormat format) {
        int stride = format.getVertexSize();
        int colourAt = format.contains(VertexFormatElement.COLOR) ? format.getOffset(VertexFormatElement.COLOR) : -1;
        int lightAt = light != KEEP_LIGHT && format.contains(VertexFormatElement.UV2) ? format.getOffset(VertexFormatElement.UV2) : -1;
        int posAt = format.getOffset(VertexFormatElement.POSITION);
        for (int i = 0; i < count; i++) {
            long v = ptr + (long) i * stride;
            if (colourAt >= 0) {
                if (recolour != null) {
                    x = MemoryUtil.memGetFloat(v + posAt);
                    y = MemoryUtil.memGetFloat(v + posAt + 4);
                    z = MemoryUtil.memGetFloat(v + posAt + 8);
                }
                int abgr = MemoryUtil.memGetInt(v + colourAt);
                int argb = (abgr & 0xFF00FF00) | (abgr & 0xFF) << 16 | (abgr >> 16) & 0xFF;
                int out = colour(argb);
                MemoryUtil.memPutInt(v + colourAt, (out & 0xFF00FF00) | (out & 0xFF) << 16 | (out >> 16) & 0xFF);
            }
            if (lightAt >= 0) MemoryUtil.memPutInt(v + lightAt, light);
        }
    }
}
