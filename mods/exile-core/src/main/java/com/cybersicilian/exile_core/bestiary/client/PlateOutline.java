package com.cybersicilian.exile_core.bestiary.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector2f;

/**
 * A pen that notes where a creature's drawn faces fall, with a grid of points over each, and leaves out the parts its
 * texture leaves clear: the brim no villager wears, the empty second layer of a zombie's head.
 */
final class PlateOutline {
    private static final float[] GRID = {0.06f, 0.28f, 0.5f, 0.72f, 0.94f};
    private static final int KEPT = 24;
    private static final Map<ResourceLocation, Optional<Solid>> TEXTURES = new LinkedHashMap<>(KEPT, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ResourceLocation, Optional<Solid>> eldest) { return size() > KEPT; }
    };

    private final ResourceLocation texture;
    /** The faces drawn in the creature's own texture, and those of anything else it wears or carries. */
    private final Faces own = new Faces(), other = new Faces();

    PlateOutline(ResourceLocation texture) { this.texture = texture; }

    VertexConsumer pen(RenderType type) { return type.toString().contains(texture.toString()) ? own : other; }

    /** The points of the faces that show; everything drawn, when none of it is in the creature's own texture. */
    List<Vector2f> points() {
        if (own.at.size() < 4) return other.points(null);
        List<Vector2f> seen = own.points(TEXTURES.computeIfAbsent(texture, PlateOutline::read).orElse(null));
        return seen.isEmpty() ? own.points(null) : seen;
    }

    private static Optional<Solid> read(ResourceLocation texture) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(texture); NativeImage image = NativeImage.read(in)) {
            int w = image.getWidth(), h = image.getHeight();
            BitSet solid = new BitSet(w * h);
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if ((image.getPixelRGBA(x, y) >>> 24) > 25) solid.set(y * w + x);
            return Optional.of(new Solid(w, h, solid));
        } catch (IOException unread) {
            return Optional.empty();
        }
    }

    /** Which texels of a texture are drawn. */
    private record Solid(int w, int h, BitSet at) {
        boolean shows(float u, float v) {
            int x = Math.floorMod((int) (u * w), w), y = Math.floorMod((int) (v * h), h);
            return at.get(y * w + x);
        }
    }

    /** Four corners to a face, each where it falls and what it shows. */
    private static final class Faces implements VertexConsumer {
        private final List<Vector2f> at = new ArrayList<>(), uv = new ArrayList<>();

        List<Vector2f> points(Solid solid) {
            List<Vector2f> out = new ArrayList<>();
            for (int q = 0; q + 3 < at.size() && q + 3 < uv.size(); q += 4) {
                for (float s : GRID) {
                    for (float t : GRID) {
                        Vector2f texel = on(uv, q, s, t);
                        if (solid == null || solid.shows(texel.x, texel.y)) out.add(on(at, q, s, t));
                    }
                }
            }
            return out;
        }

        private static Vector2f on(List<Vector2f> corners, int q, float s, float t) {
            Vector2f a = new Vector2f(corners.get(q)).lerp(corners.get(q + 1), s), b = new Vector2f(corners.get(q + 3)).lerp(corners.get(q + 2), s);
            return a.lerp(b, t);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            at.add(new Vector2f(x, y));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            uv.add(new Vector2f(u, v));
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }

        @Override
        public VertexConsumer setUv1(int u, int v) { return this; }

        @Override
        public VertexConsumer setUv2(int u, int v) { return this; }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
