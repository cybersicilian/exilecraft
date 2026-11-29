package com.cybersicilian.exile_core.pottery.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;

/** Textured boxes for the pottery renderers (block-format buffers: solid, cutout, translucent). */
final class Boxes {
    private Boxes() {}

    static final ResourceLocation CLAY = ResourceLocation.withDefaultNamespace("block/clay");
    static final ResourceLocation LAVA = ResourceLocation.withDefaultNamespace("block/lava_still");
    static final int FULL_BRIGHT = 0xF000F0;

    static TextureAtlasSprite sprite(ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(id);
    }

    /** Bit per face to draw, by {@link Direction#ordinal()}. */
    static final int ALL = 0b111111;

    /** A box from (x0, y0, z0) to (x1, y1, z1) in block units; uv follows the box's position, so voxels tile. */
    static void box(VertexConsumer vc, PoseStack.Pose pose, TextureAtlasSprite s, float x0, float y0, float z0,
                    float x1, float y1, float z1, int argb, int light, int overlay, int faces) {
        Matrix4f m = pose.pose();
        int a = (argb >>> 24) & 0xFF, r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        for (Direction d : Direction.values()) {
            if ((faces & (1 << d.ordinal())) == 0) continue;
            // shade like vanilla's directional light: top bright, sides dimmer, bottom darkest
            float shade = switch (d) { case UP -> 1f; case DOWN -> 0.5f; case NORTH, SOUTH -> 0.8f; default -> 0.6f; };
            int rr = (int) (r * shade), gg = (int) (g * shade), bb = (int) (b * shade);
            float[][] v = corners(d, x0, y0, z0, x1, y1, z1);
            for (float[] p : v) {
                float u = s.getU0() + (s.getU1() - s.getU0()) * p[3];
                float w = s.getV0() + (s.getV1() - s.getV0()) * p[4];
                vc.addVertex(m, p[0], p[1], p[2]).setColor(rr, gg, bb, a).setUv(u, w).setOverlay(overlay).setLight(light)
                        .setNormal(pose, d.getStepX(), d.getStepY(), d.getStepZ());
            }
        }
    }

    /** Four corners (x, y, z, u, v), counter-clockwise seen from outside. */
    private static float[][] corners(Direction d, float x0, float y0, float z0, float x1, float y1, float z1) {
        return switch (d) {
            case UP -> new float[][]{{x0, y1, z0, x0, z0}, {x0, y1, z1, x0, z1}, {x1, y1, z1, x1, z1}, {x1, y1, z0, x1, z0}};
            case DOWN -> new float[][]{{x0, y0, z0, x0, z0}, {x1, y0, z0, x1, z0}, {x1, y0, z1, x1, z1}, {x0, y0, z1, x0, z1}};
            case NORTH -> new float[][]{{x0, y0, z0, 1 - x0, 1 - y0}, {x0, y1, z0, 1 - x0, 1 - y1}, {x1, y1, z0, 1 - x1, 1 - y1}, {x1, y0, z0, 1 - x1, 1 - y0}};
            case SOUTH -> new float[][]{{x0, y0, z1, x0, 1 - y0}, {x1, y0, z1, x1, 1 - y0}, {x1, y1, z1, x1, 1 - y1}, {x0, y1, z1, x0, 1 - y1}};
            case WEST -> new float[][]{{x0, y0, z0, z0, 1 - y0}, {x0, y0, z1, z1, 1 - y0}, {x0, y1, z1, z1, 1 - y1}, {x0, y1, z0, z0, 1 - y1}};
            case EAST -> new float[][]{{x1, y0, z0, 1 - z0, 1 - y0}, {x1, y1, z0, 1 - z0, 1 - y1}, {x1, y1, z1, 1 - z1, 1 - y1}, {x1, y0, z1, 1 - z1, 1 - y0}};
        };
    }
}
