package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.forge.PixelFace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;

/**
 * Drawing a sprite laid flat on a block ({@link PixelFace}), a sixteenth of a block per pixel: a textured quad, and
 * the line round a mask's pixels. Carving, knapping and the anvil all draw with it.
 *
 * <p>The line is chalk on dark stock and charcoal on pale stock ({@link #inkFor}): chalk on bone or calcite does not
 * show.
 */
public final class PixelCells {
    public static final float CELL = 1.0F / PixelMask.SIZE;
    /** Act 0's warm off-white chalk, a little see-through (ARGB). */
    public static final int CHALK = 0xC8F0E4C8;
    /** Soot-dark charcoal for pale stock (ARGB). */
    public static final int CHARCOAL = 0xF02E2620;
    /** Stock brighter than this (0-255 luma of its map colour) takes charcoal. */
    private static final int PALE = 160;

    private PixelCells() {
    }

    /** The line that shows on {@code stock}: charcoal on pale stock (bone, calcite), chalk on the rest. */
    public static int inkFor(Block stock) {
        int rgb = stock.defaultMapColor().col;
        int luma = (299 * (rgb >> 16 & 0xFF) + 587 * (rgb >> 8 & 0xFF) + 114 * (rgb & 0xFF)) / 1000;
        return luma > PALE ? CHARCOAL : CHALK;
    }

    /** Whether block cell (bx, bz) is one of {@code m}'s pixels. */
    public static boolean in(Direction facing, PixelMask m, int bx, int bz) {
        if (bx < 0 || bz < 0 || bx >= PixelMask.SIZE || bz >= PixelMask.SIZE) {
            return false;
        }
        int[] p = PixelFace.toSprite(facing, bx, bz);
        return m.has(p[0], p[1]);
    }

    /** One quad, corners a b c d, the texture's (u0, v0)-(u1, v1) over it, grey {@code shade}. */
    public static void quad(VertexConsumer out, PoseStack.Pose pose, int light, int overlay, int shade,
                            float u0, float v0, float u1, float v1, float nx, float ny, float nz,
                            float ax, float ay, float az, float bx, float by, float bz,
                            float cx, float cy, float cz, float dx, float dy, float dz) {
        out.addVertex(pose, ax, ay, az).setColor(shade, shade, shade, 255).setUv(u0, v0).setOverlay(overlay)
                .setLight(light).setNormal(pose, nx, ny, nz);
        out.addVertex(pose, bx, by, bz).setColor(shade, shade, shade, 255).setUv(u0, v1).setOverlay(overlay)
                .setLight(light).setNormal(pose, nx, ny, nz);
        out.addVertex(pose, cx, cy, cz).setColor(shade, shade, shade, 255).setUv(u1, v1).setOverlay(overlay)
                .setLight(light).setNormal(pose, nx, ny, nz);
        out.addVertex(pose, dx, dy, dz).setColor(shade, shade, shade, 255).setUv(u1, v0).setOverlay(overlay)
                .setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** Chalk round {@code m}'s pixels at height {@code h}: every edge between a pixel of it and one outside it. */
    public static void outline(Direction facing, PixelMask m, float h, PoseStack pose, VertexConsumer lines) {
        outline(facing, m, h, pose, lines, CHALK);
    }

    /** As {@link #outline(Direction, PixelMask, float, PoseStack, VertexConsumer)}, in {@code ink} (ARGB). */
    public static void outline(Direction facing, PixelMask m, float h, PoseStack pose, VertexConsumer lines, int ink) {
        PoseStack.Pose last = pose.last();
        for (int bz = 0; bz < PixelMask.SIZE; bz++) {
            for (int bx = 0; bx < PixelMask.SIZE; bx++) {
                if (!in(facing, m, bx, bz)) {
                    continue;
                }
                float x0 = bx * CELL;
                float z0 = bz * CELL;
                float x1 = x0 + CELL;
                float z1 = z0 + CELL;
                if (!in(facing, m, bx, bz - 1)) {
                    line(lines, last, ink, x0, h, z0, x1, h, z0);
                }
                if (!in(facing, m, bx, bz + 1)) {
                    line(lines, last, ink, x0, h, z1, x1, h, z1);
                }
                if (!in(facing, m, bx - 1, bz)) {
                    line(lines, last, ink, x0, h, z0, x0, h, z1);
                }
                if (!in(facing, m, bx + 1, bz)) {
                    line(lines, last, ink, x1, h, z0, x1, h, z1);
                }
            }
        }
    }

    public static void line(VertexConsumer lines, PoseStack.Pose pose, float ax, float ay, float az,
                             float bx, float by, float bz) {
        line(lines, pose, CHALK, ax, ay, az, bx, by, bz);
    }

    /** One line from a to b in {@code ink} (ARGB). */
    public static void line(VertexConsumer lines, PoseStack.Pose pose, int ink, float ax, float ay, float az,
                            float bx, float by, float bz) {
        int r = ink >> 16 & 0xFF;
        int g = ink >> 8 & 0xFF;
        int b = ink & 0xFF;
        int a = ink >>> 24;
        float nx = bx - ax;
        float nz = bz - az;
        float len = (float) Math.sqrt(nx * nx + nz * nz);
        lines.addVertex(pose, ax, ay, az).setColor(r, g, b, a).setNormal(pose, nx / len, 0.0F, nz / len);
        lines.addVertex(pose, bx, by, bz).setColor(r, g, b, a).setNormal(pose, nx / len, 0.0F, nz / len);
    }
}
