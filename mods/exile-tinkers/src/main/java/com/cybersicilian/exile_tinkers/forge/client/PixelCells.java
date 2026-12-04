package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.forge.PixelFace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.Direction;

/**
 * Drawing a sprite laid flat on a block ({@link PixelFace}), a sixteenth of a block per pixel: a textured quad, and
 * the chalk line round a mask's pixels. Carving and the anvil both draw with it.
 */
public final class PixelCells {
    public static final float CELL = 1.0F / PixelMask.SIZE;
    private static final int R = 240;
    private static final int G = 228;
    private static final int B = 200;

    private PixelCells() {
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
                    line(lines, last, x0, h, z0, x1, h, z0);
                }
                if (!in(facing, m, bx, bz + 1)) {
                    line(lines, last, x0, h, z1, x1, h, z1);
                }
                if (!in(facing, m, bx - 1, bz)) {
                    line(lines, last, x0, h, z0, x0, h, z1);
                }
                if (!in(facing, m, bx + 1, bz)) {
                    line(lines, last, x1, h, z0, x1, h, z1);
                }
            }
        }
    }

    private static void line(VertexConsumer lines, PoseStack.Pose pose, float ax, float ay, float az,
                             float bx, float by, float bz) {
        float nx = bx - ax;
        float nz = bz - az;
        float len = (float) Math.sqrt(nx * nx + nz * nz);
        lines.addVertex(pose, ax, ay, az).setColor(R, G, B, 200).setNormal(pose, nx / len, 0.0F, nz / len);
        lines.addVertex(pose, bx, by, bz).setColor(R, G, B, 200).setNormal(pose, nx / len, 0.0F, nz / len);
    }
}
