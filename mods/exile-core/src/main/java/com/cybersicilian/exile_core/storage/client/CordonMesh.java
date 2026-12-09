package com.cybersicilian.exile_core.storage.client;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * The geometry of a stockpile's cordon, shared by the posts' own renderer ({@link PostRenderer}) and the roping guide
 * ({@link RopeGuide}): a sagging span of twine between two points, as two crossed ribbons so it reads from any side,
 * and the trodden floor over the ground inside the posts. Both are lit by the world along their length.
 *
 * <p>Coordinates are in the pose's local space, whose origin sits at world {@code (ox, oy, oz)}: a post's block for the
 * block-entity renderer, the camera for a level-stage renderer. {@code rgb} tints, {@code alpha} fades (use a
 * translucent render type for anything under 255).
 */
final class CordonMesh {
    /** Our stockpile art (tools/textures/stockpile.py). */
    static final ResourceLocation ROPE = tex("stockpile_rope"), FLOOR = tex("stockpile_floor");
    /** Rope height above a post's floor (the post is 13/16 tall). */
    static final float ROPE_Y = 0.75f;
    private static final float ROPE_W = 0.04f;

    private CordonMesh() {}

    static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/entity/" + name + ".png");
    }

    /** One span of rope from a to b, sagging in the middle by up to 0.3 of a block. */
    static void span(VertexConsumer vc, PoseStack.Pose pose, Level level, double ox, double oy, double oz,
                     float ax, float ay, float az, float bx, float by, float bz, int rgb, int alpha) {
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float flat = Mth.sqrt(dx * dx + dz * dz), len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0e-3f) return;
        int n = Math.max(2, Mth.ceil(len * 3));
        float sag = Math.min(0.3f, 0.04f * len);
        // Horizontal, across the span (a span straight up or down crosses along x).
        float nx = flat < 1.0e-3f ? 1 : -dz / flat, nz = flat < 1.0e-3f ? 0 : dx / flat;
        float px = nx * ROPE_W, pz = nz * ROPE_W;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < n; i++) {
            float t0 = i / (float) n, t1 = (i + 1) / (float) n;
            float sx = ax + dx * t0, sz = az + dz * t0, sy = ay + dy * t0 - sag * 4 * t0 * (1 - t0);
            float ex = ax + dx * t1, ez = az + dz * t1, ey = ay + dy * t1 - sag * 4 * t1 * (1 - t1);
            at.set(Mth.floor(ox + (sx + ex) / 2), Mth.floor(oy + (sy + ey) / 2), Mth.floor(oz + (sz + ez) / 2));
            int light = LevelRenderer.getLightColor(level, at);
            // Upright ribbon.
            vertex(vc, pose, sx, sy - ROPE_W, sz, 0, 0, rgb, alpha, light, nx, 0, nz);
            vertex(vc, pose, ex, ey - ROPE_W, ez, 0, 1, rgb, alpha, light, nx, 0, nz);
            vertex(vc, pose, ex, ey + ROPE_W, ez, 1, 1, rgb, alpha, light, nx, 0, nz);
            vertex(vc, pose, sx, sy + ROPE_W, sz, 1, 0, rgb, alpha, light, nx, 0, nz);
            // Flat ribbon.
            vertex(vc, pose, sx - px, sy, sz - pz, 0, 0, rgb, alpha, light, 0, 1, 0);
            vertex(vc, pose, ex - px, ey, ez - pz, 0, 1, rgb, alpha, light, 0, 1, 0);
            vertex(vc, pose, ex + px, ey, ez + pz, 1, 1, rgb, alpha, light, 0, 1, 0);
            vertex(vc, pose, sx + px, sy, sz + pz, 1, 0, rgb, alpha, light, 0, 1, 0);
        }
    }

    /**
     * Trodden earth over each ground cell in world x {@code [x0, x1)} and z {@code [z0, z1)} at height {@code y} that
     * stands on something, just above the floor.
     */
    static void floor(VertexConsumer vc, PoseStack.Pose pose, Level level, double ox, double oy, double oz,
                      int x0, int z0, int x1, int z1, int y, int alpha) {
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        float fy = (float) (y - oy) + 0.02f;
        for (int x = x0; x < x1; x++) {
            for (int z = z0; z < z1; z++) {
                cell.set(x, y - 1, z);
                if (level.getBlockState(cell).isAir()) continue;
                cell.set(x, y, z);
                int light = LevelRenderer.getLightColor(level, cell);
                float lx = (float) (x - ox), lz = (float) (z - oz);
                vertex(vc, pose, lx, fy, lz, 0, 0, 0xFFFFFF, alpha, light, 0, 1, 0);
                vertex(vc, pose, lx, fy, lz + 1, 0, 1, 0xFFFFFF, alpha, light, 0, 1, 0);
                vertex(vc, pose, lx + 1, fy, lz + 1, 1, 1, 0xFFFFFF, alpha, light, 0, 1, 0);
                vertex(vc, pose, lx + 1, fy, lz, 1, 0, 0xFFFFFF, alpha, light, 0, 1, 0);
            }
        }
    }

    static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, int rgb,
                       int alpha, int light, float nx, float ny, float nz) {
        vc.addVertex(pose, x, y, z).setColor(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
