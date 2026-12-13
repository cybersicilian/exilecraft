package com.cybersicilian.exile_tinkers.forge.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Rebuilds one layer of a baked item model pixel by pixel, so single pixels can be left out or shaded. An item layer
 * (vanilla's, Mantle's for Tinkers) is a front and a back quad over the whole sprite plus strips round its edges; this
 * finds that layer's front and back quads by sprite, reads their geometry, and replaces the layer with one front and
 * one back quad per kept pixel and a side wherever a kept pixel meets a gap. A layer with a front and no back (Mantle's
 * flat GUI quad) gets front pixels only. Tint, shade, light and colour are the
 * original quads', so it draws as before except where told. {@link #reshape} redraws a layer to another outline the same
 * way (a forged part's profile, #2912).
 */
final class PixelQuads {
    /** BLOCK vertex format: 8 ints per vertex; position 0-2, colour 3, uv 4-5, light 6. */
    private static final int STRIDE = 8;

    /** Which pixels of the sprite to leave out and which to darken. */
    record Marks(Set<Long> drop, Set<Long> shade) {
        static long key(int x, int y) {
            return ((long) x << 32) | (y & 0xFFFFFFFFL);
        }
    }

    private record Face(BakedQuad quad, Vector3f origin, Vector3f ex, Vector3f ey, int[][] corners) {
    }

    /**
     * A layer redrawn to another outline (#2912): an {@code n} x {@code n} grid over the sprite's square. A cell is
     * drawn where {@code kept} says, darkened by {@code shade} (1 leaves it be), and takes its texture from the
     * sprite's own pixel ({@code srcX}, {@code srcY}), so the material's look is carried onto the new shape.
     */
    record Shape(int n, boolean[] kept, float[] shade, int[] srcX, int[] srcY) {
        boolean kept(int x, int y) {
            return x >= 0 && y >= 0 && x < n && y < n && kept[y * n + x];
        }
    }

    /**
     * {@code quads} with {@code sprite}'s layer redrawn to {@code shape}: a front and a back quad a kept cell and a
     * side wherever a kept cell meets a gap, as {@link #rebuild} does, but over the shape's cells and with each cell
     * textured from the pixel the shape names. Unchanged when the layer isn't found.
     */
    static List<BakedQuad> reshape(List<BakedQuad> quads, TextureAtlasSprite sprite, Shape shape) {
        Face front = null;
        Face back = null;
        int at = -1;
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad q = quads.get(i);
            if (q.getSprite() != sprite || !spansSprite(q, sprite)) {
                continue;
            }
            if (q.getDirection() == Direction.SOUTH && front == null) {
                front = face(q, sprite);
                at = at < 0 ? i : at;
            } else if (q.getDirection() == Direction.NORTH && back == null) {
                back = face(q, sprite);
                at = at < 0 ? i : at;
            }
        }
        if (front == null) {
            return quads;
        }
        int n = shape.n();
        int w = sprite.contents().width();
        int h = sprite.contents().height();
        List<BakedQuad> layer = new ArrayList<>();
        Vector3f depth = back == null ? null : new Vector3f(back.origin()).sub(front.origin());
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (!shape.kept(x, y)) {
                    continue;
                }
                int i = y * n + x;
                float k = shape.shade()[i];
                int sx = shape.srcX()[i];
                int sy = shape.srcY()[i];
                layer.add(cell(front, sprite, x, y, n, sx, sy, w, h, k));
                if (back == null) {
                    continue;
                }
                layer.add(cell(back, sprite, x, y, n, sx, sy, w, h, k));
                int[][] steps = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
                for (int[] s : steps) {
                    if (!shape.kept(x + s[0], y + s[1])) {
                        layer.add(wall(front, depth, sprite, x, y, n, sx, sy, w, h, s[0], s[1], k * 0.85F));
                    }
                }
            }
        }
        List<BakedQuad> out = new ArrayList<>(quads.size() + layer.size());
        for (int i = 0; i < quads.size(); i++) {
            if (i == at) {
                out.addAll(layer);
            }
            if (quads.get(i).getSprite() != sprite) {
                out.add(quads.get(i));
            }
        }
        return out;
    }

    /** A shape cell's quad on {@code f}'s plane, textured from the sprite's pixel (sx, sy). */
    private static BakedQuad cell(Face f, TextureAtlasSprite sprite, int x, int y, int n, int sx, int sy, int w, int h,
                                  float k) {
        QuadBakingVertexConsumer b = start(f.quad(), sprite, f.quad().getDirection());
        Direction dir = f.quad().getDirection();
        Vector3f normal = new Vector3f(dir.getStepX(), dir.getStepY(), dir.getStepZ());
        for (int[] c : f.corners()) {
            vertex(b, f, at(f, (x + c[0]) / (float) n, (y + c[1]) / (float) n),
                    sprite.getU((sx + c[0]) / (float) w), sprite.getV((sy + c[1]) / (float) h), normal, k);
        }
        return b.bakeQuad();
    }

    /** The wall where shape cell (x, y) meets a gap one step {@code (dx, dy)} away, front plane to back. */
    private static BakedQuad wall(Face front, Vector3f depth, TextureAtlasSprite sprite, int x, int y, int n, int sx,
                                  int sy, int w, int h, int dx, int dy, float k) {
        float ax;
        float ay;
        float bx;
        float by;
        if (dx != 0) {
            ax = bx = (x + (dx > 0 ? 1 : 0)) / (float) n;
            ay = y / (float) n;
            by = (y + 1) / (float) n;
        } else {
            ay = by = (y + (dy > 0 ? 1 : 0)) / (float) n;
            ax = x / (float) n;
            bx = (x + 1) / (float) n;
        }
        Vector3f p0 = at(front, ax, ay);
        Vector3f p1 = at(front, bx, by);
        Vector3f p2 = new Vector3f(p1).add(depth);
        Vector3f p3 = new Vector3f(p0).add(depth);
        Vector3f out = new Vector3f(dx != 0 ? front.ex() : front.ey()).mul(dx != 0 ? dx : dy).normalize();
        Vector3f wound = new Vector3f(p1).sub(p0).cross(new Vector3f(p3).sub(p0));
        Vector3f[] ring = wound.dot(out) >= 0 ? new Vector3f[]{p0, p3, p2, p1} : new Vector3f[]{p0, p1, p2, p3};
        Direction dir = Direction.getNearest(out.x(), out.y(), out.z());
        QuadBakingVertexConsumer b = start(front.quad(), sprite, dir);
        float u0 = sprite.getU(sx / (float) w);
        float u1 = sprite.getU((sx + 1) / (float) w);
        float v0 = sprite.getV(sy / (float) h);
        float v1 = sprite.getV((sy + 1) / (float) h);
        float[][] uv = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
        for (int i = 0; i < 4; i++) {
            vertex(b, front, ring[i], uv[i][0], uv[i][1], out, k);
        }
        return b.bakeQuad();
    }

    private PixelQuads() {
    }

    /** {@code quads} with {@code sprite}'s layer rebuilt by {@code marks}; unchanged when the layer isn't found. */
    static List<BakedQuad> rebuild(List<BakedQuad> quads, TextureAtlasSprite sprite, Marks marks) {
        Face front = null;
        Face back = null;
        int at = -1;
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad q = quads.get(i);
            if (q.getSprite() != sprite || !spansSprite(q, sprite)) {
                continue;
            }
            if (q.getDirection() == Direction.SOUTH && front == null) {
                front = face(q, sprite);
                at = at < 0 ? i : at;
            } else if (q.getDirection() == Direction.NORTH && back == null) {
                back = face(q, sprite);
                at = at < 0 ? i : at;
            }
        }
        if (front == null) {
            return quads;
        }
        List<BakedQuad> layer = layer(front, back, sprite, marks);
        List<BakedQuad> out = new ArrayList<>(quads.size() + layer.size());
        for (int i = 0; i < quads.size(); i++) {
            if (i == at) {
                out.addAll(layer);
            }
            if (quads.get(i).getSprite() != sprite) {
                out.add(quads.get(i));
            }
        }
        return out;
    }

    /**
     * How far a model has shifted its sprite from where an item draws it (Tinkers' part models carry an
     * {@code offset}, so a loose part's icon sits centred), in model units: {x, y}. Read off the first front quad, whole
     * or one pixel of a rebuilt layer; {0, 0} when there is none.
     */
    static float[] spriteShift(List<BakedQuad> quads) {
        for (BakedQuad q : quads) {
            if (q.getDirection() != Direction.SOUTH) {
                continue;
            }
            TextureAtlasSprite sprite = q.getSprite();
            int[] d = q.getVertices();
            float fx = frac(Float.intBitsToFloat(d[4]), sprite.getU0(), sprite.getU1());
            float fy = frac(Float.intBitsToFloat(d[5]), sprite.getV0(), sprite.getV1());
            return new float[]{Float.intBitsToFloat(d[0]) - fx, Float.intBitsToFloat(d[1]) - (1.0F - fy)};
        }
        return new float[]{0.0F, 0.0F};
    }

    private static List<BakedQuad> layer(Face front, @Nullable Face back, TextureAtlasSprite sprite, Marks marks) {
        int w = sprite.contents().width();
        int h = sprite.contents().height();
        List<BakedQuad> out = new ArrayList<>();
        Vector3f depth = back == null ? null : new Vector3f(back.origin()).sub(front.origin());
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!kept(sprite, marks, x, y, w, h)) {
                    continue;
                }
                float k = marks.shade().contains(Marks.key(x, y)) ? 0.6F : 1.0F;
                out.add(pixel(front, sprite, x, y, w, h, k));
                if (back == null) {
                    continue;
                }
                out.add(pixel(back, sprite, x, y, w, h, k));
                int[][] steps = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
                for (int[] s : steps) {
                    if (!kept(sprite, marks, x + s[0], y + s[1], w, h)) {
                        out.add(side(front, depth, sprite, x, y, w, h, s[0], s[1], k * 0.85F));
                    }
                }
            }
        }
        return out;
    }

    private static boolean kept(TextureAtlasSprite sprite, Marks marks, int x, int y, int w, int h) {
        return x >= 0 && y >= 0 && x < w && y < h && !sprite.contents().isTransparent(0, x, y)
                && !marks.drop().contains(Marks.key(x, y));
    }

    /** A pixel's quad on {@code f}'s plane, wound as {@code f}'s own quad is. */
    private static BakedQuad pixel(Face f, TextureAtlasSprite sprite, int x, int y, int w, int h, float k) {
        QuadBakingVertexConsumer b = start(f.quad(), sprite, f.quad().getDirection());
        Direction dir = f.quad().getDirection();
        Vector3f n = new Vector3f(dir.getStepX(), dir.getStepY(), dir.getStepZ());
        for (int[] c : f.corners()) {
            float fx = (x + c[0]) / (float) w;
            float fy = (y + c[1]) / (float) h;
            vertex(b, f, at(f, fx, fy), sprite.getU(fx), sprite.getV(fy), n, k);
        }
        return b.bakeQuad();
    }

    /** The wall where pixel (x, y) meets a gap one step {@code (sx, sy)} away, front plane to back. */
    private static BakedQuad side(Face front, Vector3f depth, TextureAtlasSprite sprite, int x, int y, int w, int h,
                                  int sx, int sy, float k) {
        float ax;
        float ay;
        float bx;
        float by;
        if (sx != 0) {
            ax = bx = (x + (sx > 0 ? 1 : 0)) / (float) w;
            ay = y / (float) h;
            by = (y + 1) / (float) h;
        } else {
            ay = by = (y + (sy > 0 ? 1 : 0)) / (float) h;
            ax = x / (float) w;
            bx = (x + 1) / (float) w;
        }
        Vector3f p0 = at(front, ax, ay);
        Vector3f p1 = at(front, bx, by);
        Vector3f p2 = new Vector3f(p1).add(depth);
        Vector3f p3 = new Vector3f(p0).add(depth);
        Vector3f out = new Vector3f(sx != 0 ? front.ex() : front.ey()).mul(sx != 0 ? sx : sy).normalize();
        Vector3f wound = new Vector3f(p1).sub(p0).cross(new Vector3f(p3).sub(p0));
        Vector3f[] ring = wound.dot(out) >= 0 ? new Vector3f[]{p0, p3, p2, p1} : new Vector3f[]{p0, p1, p2, p3};
        Direction dir = Direction.getNearest(out.x(), out.y(), out.z());
        QuadBakingVertexConsumer b = start(front.quad(), sprite, dir);
        float u0 = sprite.getU(x / (float) w);
        float u1 = sprite.getU((x + 1) / (float) w);
        float v0 = sprite.getV(y / (float) h);
        float v1 = sprite.getV((y + 1) / (float) h);
        float[][] uv = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
        for (int i = 0; i < 4; i++) {
            vertex(b, front, ring[i], uv[i][0], uv[i][1], out, k);
        }
        return b.bakeQuad();
    }

    private static QuadBakingVertexConsumer start(BakedQuad like, TextureAtlasSprite sprite, Direction dir) {
        QuadBakingVertexConsumer b = new QuadBakingVertexConsumer();
        b.setSprite(sprite);
        b.setTintIndex(like.getTintIndex());
        b.setDirection(dir);
        b.setShade(like.isShade());
        b.setHasAmbientOcclusion(like.hasAmbientOcclusion());
        return b;
    }

    private static void vertex(QuadBakingVertexConsumer b, Face f, Vector3f p, float u, float v, Vector3f n, float k) {
        int[] data = f.quad().getVertices();
        int color = data[3];
        int light = data[6];
        b.addVertex(p.x(), p.y(), p.z())
                .setColor(Math.round((color & 0xFF) * k), Math.round(((color >> 8) & 0xFF) * k),
                        Math.round(((color >> 16) & 0xFF) * k), (color >>> 24) & 0xFF)
                .setUv(u, v)
                .setUv2(light & 0xFFFF, (light >>> 16) & 0xFFFF)
                .setNormal(n.x(), n.y(), n.z());
    }

    private static Vector3f at(Face f, float fx, float fy) {
        return new Vector3f(f.origin()).add(new Vector3f(f.ex()).mul(fx)).add(new Vector3f(f.ey()).mul(fy));
    }

    /** A face's plane as origin + fx * ex + fy * ey over the sprite's 0..1 square, and its corners' order. */
    private static Face face(BakedQuad q, TextureAtlasSprite sprite) {
        int[] d = q.getVertices();
        Vector3f[] pos = new Vector3f[4];
        int[][] corners = new int[4][2];
        Vector3f origin = null;
        Vector3f atX = null;
        Vector3f atY = null;
        for (int i = 0; i < 4; i++) {
            int o = i * STRIDE;
            pos[i] = new Vector3f(Float.intBitsToFloat(d[o]), Float.intBitsToFloat(d[o + 1]),
                    Float.intBitsToFloat(d[o + 2]));
            int cx = Math.round(frac(Float.intBitsToFloat(d[o + 4]), sprite.getU0(), sprite.getU1()));
            int cy = Math.round(frac(Float.intBitsToFloat(d[o + 5]), sprite.getV0(), sprite.getV1()));
            corners[i] = new int[]{cx, cy};
            if (cx == 0 && cy == 0) {
                origin = pos[i];
            } else if (cx == 1 && cy == 0) {
                atX = pos[i];
            } else if (cx == 0 && cy == 1) {
                atY = pos[i];
            }
        }
        if (origin == null || atX == null || atY == null) {
            return null;
        }
        return new Face(q, origin, new Vector3f(atX).sub(origin), new Vector3f(atY).sub(origin), corners);
    }

    private static float frac(float v, float lo, float hi) {
        return hi == lo ? 0.0F : (v - lo) / (hi - lo);
    }

    private static boolean spansSprite(BakedQuad q, TextureAtlasSprite sprite) {
        int[] d = q.getVertices();
        float uMin = Float.MAX_VALUE;
        float uMax = -Float.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            float u = Float.intBitsToFloat(d[i * STRIDE + 4]);
            uMin = Math.min(uMin, u);
            uMax = Math.max(uMax, u);
        }
        float span = sprite.getU1() - sprite.getU0();
        return Math.abs(uMin - sprite.getU0()) < span * 0.01F && Math.abs(uMax - sprite.getU1()) < span * 0.01F;
    }
}
