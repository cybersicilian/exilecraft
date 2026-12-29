package com.cybersicilian.exile_core.client.perf;

import java.lang.reflect.Method;
import java.util.Collection;
import net.caffeinemc.mods.sodium.mixin.core.render.texture.TextureAtlasAccessor;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Replay the installed terrain encoder and woven uniform arithmetic, then model the GLSL decode. */
public final class TerrainUV {
    public static float[] capture(float u, float v) { return new float[]{u, v}; }

    private static float vanilla(int n, int sub) { return (float)(1.0 / 32768 - 1.0 / n / sub); }

    private static float uniform(int w, int h, int sub) throws Exception {
        var cls = Class.forName("net.caffeinemc.mods.sodium.client.render.chunk.shader.DefaultShaderInterface");
        var method = cls.getMethod("sample", Object.class, TextureAtlasAccessor.class, double.class);
        var atlas = new TextureAtlasAccessor() {
            public int sodium$getWidth() { return w; }
            public int sodium$getHeight() { return h; }
        };
        float[] pair = (float[])method.invoke(null, null, atlas, (double)sub);
        assert pair[0] == vanilla(w, sub);
        return pair[1];
    }

    private static Method encoder() throws Exception {
        var cls = Class.forName("net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.impl.CompactChunkVertex");
        Method encode = cls.getDeclaredMethod("encodeTexture", float.class, float.class);
        encode.setAccessible(true);
        return encode;
    }

    private static double inward(int bits, float shrink, int height, int y, int sign) {
        float decoded = (bits & 32767) / 32768f + ((bits & 32768) == 0 ? -shrink : shrink);
        return ((double)decoded * height - y) * sign;
    }

    static void controls() throws Exception {
        Method encode = encoder();
        for (int h : new int[]{256, 4096, 8192, 16384, 22016, 32768, 4863, 33024})
            assert uniform(8192, h, 256) == vanilla(h, 256);
        long samples = 0;
        for (int h = 256; h <= AtlasRows.MAX_HEIGHT; h += 256) {
            for (int sub : new int[]{16, 256, 4096}) {
                float v = uniform(8192, h, sub);
                for (int y = 0; y < h; y++) {
                    float mid = (y + .5f) / h;
                    for (int sign = 1; sign >= -1; sign -= 2) {
                        int edge = sign == 1 ? y : y + 1;
                        int bits = (int)encode.invoke(null, mid, (float)edge / h);
                        double inside = inward(bits, v, h, edge, sign);
                        assert inside >= 0 && inside <= .56 : h + " row=" + edge + " offset=" + inside;
                        samples++;
                    }
                }
            }
        }
        System.out.println("Integer row endpoints inside: " + samples);
    }

    static void precision(Collection<TextureAtlasSprite> sprites, int width, int height) throws Exception {
        Method encode = encoder();
        float before = vanilla(height, 256);
        float after = uniform(width, height, 256);
        if (Integer.bitCount(height) == 1) assert before == after;
        int outside = 0;
        double worst = 0, min = 1, max = 0;
        for (var sprite : sprites) {
            float mid = (sprite.getV0() + sprite.getV1()) * .5f;
            for (int sign = 1; sign >= -1; sign -= 2) {
                int y = sprite.getY() + (sign == 1 ? 0 : sprite.contents().height());
                float v = sign == 1 ? sprite.getV0() : sprite.getV1();
                int bits = (int)encode.invoke(null, mid, v);
                double old = inward(bits, before, height, y, sign);
                if (old < 0) outside++;
                worst = Math.max(worst, -old);
                double inside = inward(bits, after, height, y, sign);
                assert inside >= 0 && inside < .5 : inside;
                min = Math.min(min, inside);
                max = Math.max(max, inside);
                float inset = sprite.getV(sign == 1 ? .05f : .95f);
                int partial = (int)encode.invoke(null, mid, inset);
                double d = inward(partial, after, height, y, sign);
                assert d >= 0 && d < sprite.contents().height();
            }
        }
        System.out.printf("Sodium model: %d -> 0/%d outward endpoints, worst %.6f out, now %.6f..%.6f in%n",
                outside, sprites.size()*2, worst, min, max);
    }
}
