package com.cybersicilian.exile_core.ui.client.board;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws on a {@link WorldBoard} in its own pixels: from its top-left corner, y down, {@code z} out toward the reader.
 * The pose is the board's (y up from its foot, one unit a pixel), so items and quads keep their winding; only text is
 * flipped.
 */
public final class BoardPainter {
    static final RenderType SHEET = RenderType.entityCutoutNoCull(
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "textures/entity/world_board.png"));
    private static final float SHEET_W = 128, SHEET_H = 160;

    private final PoseStack pose;
    private final MultiBufferSource buffers;
    private final int light;

    BoardPainter(PoseStack pose, MultiBufferSource buffers, int light) {
        this.pose = pose;
        this.buffers = buffers;
        this.light = light;
    }

    /** The same board read by another light. */
    BoardPainter by(int other) { return new BoardPainter(pose, buffers, other); }

    /** A piece of the sheet, {@code w} by {@code h} of its pixels from (u, v). */
    public void piece(float x, float y, float z, int w, int h, int u, int v) { piece(x, y, z, w, h, u, v, w, h, 255); }

    void piece(float x, float y, float z, float w, float h, float u, float v, float uw, float vh, int shade) {
        VertexConsumer vc = buffers.getBuffer(SHEET);
        PoseStack.Pose p = pose.last();
        float top = WorldBoard.SIDE - y, low = top - h;
        corner(vc, p, x, low, z, u, v + vh, shade, 0, 0, 1);
        corner(vc, p, x + w, low, z, u + uw, v + vh, shade, 0, 0, 1);
        corner(vc, p, x + w, top, z, u + uw, v, shade, 0, 0, 1);
        corner(vc, p, x, top, z, u, v, shade, 0, 0, 1);
    }

    /** A wooden bar of the sheet's edge strip: its sides, back, top and bottom, behind {@code z}. */
    void bar(float x, float y, float z, float w, float h, float deep) {
        VertexConsumer vc = buffers.getBuffer(SHEET);
        PoseStack.Pose p = pose.last();
        float top = WorldBoard.SIDE - y, low = top - h, back = z - deep, r = x + w;
        float u = 72, u1 = 72 + deep, v1 = Math.min(72, h);
        quad(vc, p, x, low, back, x, low, z, x, top, z, x, top, back, u, u1, v1, -1, 0, 0);
        quad(vc, p, r, low, z, r, low, back, r, top, back, r, top, z, u, u1, v1, 1, 0, 0);
        quad(vc, p, r, low, back, x, low, back, x, top, back, r, top, back, u, 80, v1, 0, 0, -1);
        quad(vc, p, x, top, z, r, top, z, r, top, back, x, top, back, u, u1, 8, 0, 1, 0);
        quad(vc, p, x, low, back, r, low, back, r, low, z, x, low, z, u, u1, 8, 0, -1, 0);
    }

    private void quad(VertexConsumer vc, PoseStack.Pose p, float ax, float ay, float az, float bx, float by, float bz,
                      float cx, float cy, float cz, float dx, float dy, float dz, float u, float u1, float v1, float nx, float ny, float nz) {
        corner(vc, p, ax, ay, az, u, v1, 255, nx, ny, nz);
        corner(vc, p, bx, by, bz, u1, v1, 255, nx, ny, nz);
        corner(vc, p, cx, cy, cz, u1, 0, 255, nx, ny, nz);
        corner(vc, p, dx, dy, dz, u, 0, 255, nx, ny, nz);
    }

    private void corner(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v, int shade,
                        float nx, float ny, float nz) {
        vc.addVertex(p, x, y, z).setColor(shade, shade, shade, 255).setUv(u / SHEET_W, v / SHEET_H)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }

    /** A picture of an item, {@code size} across, its middle at (cx, cy), laid nearly flat on the board. */
    void item(ItemStack stack, float cx, float cy, float z, float size) {
        Minecraft mc = Minecraft.getInstance();
        pose.pushPose();
        pose.translate(cx, WorldBoard.SIDE - cy, z);
        pose.scale(size, size, 0.4f);
        mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, light, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
        pose.popPose();
    }

    /**
     * A figure (a count) in a box, shrunk to fit it, against its right edge and edged all round in {@code rim}, the way
     * a count reads over the picture it sits on.
     */
    void figure(Component words, float x, float y, float z, float w, float h, int colour, int rim) {
        Font font = Minecraft.getInstance().font;
        int wide = font.width(words);
        if (wide == 0) return;
        float scale = Math.min(h / font.lineHeight, w / (wide + 1f));
        pose.pushPose();
        pose.translate(x + w - wide * scale, WorldBoard.SIDE - y - (h - font.lineHeight * scale) / 2, z);
        pose.scale(scale, -scale, scale);
        font.drawInBatch8xOutline(words.getVisualOrderText(), 0, 0.5f, colour, rim, pose.last().pose(), buffers, light);
        pose.popPose();
    }

    /** Keep long stack names legible between the two tacks. Preserve item styling and localised line breaks. */
    public void nameplate(Component name, int ink) {
        Font font = Minecraft.getInstance().font;
        int width = WorldBoard.SIDE - 26;
        int pixels = font.width(name);
        if (pixels > width * 3) {
            var lines = font.split(name, Math.max(width * 3, (pixels + 1) / 2 + 24));
            if (lines.size() == 2) {
                float scale = Math.min(3.4f / font.lineHeight, (float) width / Math.max(1,
                        Math.max(font.width(lines.get(0)), font.width(lines.get(1)))));
                pose.pushPose();
                pose.translate(WorldBoard.SIDE / 2f, WorldBoard.SIDE - 8.8f, 0.4f);
                pose.scale(scale, -scale, scale);
                for (int i = 0; i < 2; i++) {
                    var line = lines.get(i);
                    font.drawInBatch(line, -font.width(line) / 2f, (i - 1) * font.lineHeight, ink, false,
                            pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
                }
                pose.popPose();
                return;
            }
        }
        text(name, 13, 5.5f, 0.4f, width, 7, 0.5f, ink);
    }

    /** Words in a box, shrunk to fit it, from its left edge ({@code align} 0), middle (0.5) or right (1). */
    public void text(Component words, float x, float y, float z, float w, float h, float align, int colour) {
        Font font = Minecraft.getInstance().font;
        int wide = font.width(words);
        if (wide == 0) return;
        float scale = Math.min(h / font.lineHeight, w / wide);
        pose.pushPose();
        pose.translate(x + (w - wide * scale) * Mth.clamp(align, 0, 1), WorldBoard.SIDE - y - (h - font.lineHeight * scale) / 2, z);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(words, 0, 0.5f, colour, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }
}
