package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Tells;
import com.cybersicilian.exile_core.ledger.client.LedgerScreen;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;

/**
 * The sneak-look slip (docs/diegetic-tells.md, layer 4): a strip of Ledger paper under a tell, one icon and figure per
 * line. A line the looker's skills can't read keeps its icon and shows a faded ? and the icon of the skill that reads
 * it, as the look-at panel does (docs/look-at-panel.md). Drawn in the pose {@link TellRenderer} sets up.
 */
final class SlipPaper {
    /** Pixels to blocks, like a mark's name strip; the slip hangs this far under the tell's centre. */
    static final float SCALE = 0.011f, BELOW = 0.27f;
    static final int ROW = 11, ICON = 9, PAD = 4, GAP = 3;

    private SlipPaper() {}

    static void draw(PoseStack pose, MultiBufferSource buffers, Minecraft mc, List<Tells.Slip> lines) {
        Font font = mc.font;
        Component unread = Component.literal("?");
        int text = 0;
        for (Tells.Slip s : lines) text = Math.max(text, s.read() ? font.width(s.value()) : font.width(unread) + GAP + ICON);
        float half = (ICON + GAP + text) / 2f + PAD, h = lines.size() * ROW + PAD * 2 - 2;
        pose.pushPose();
        pose.translate(0, -BELOW, 0);
        pose.scale(SCALE, -SCALE, SCALE);   // text space: y runs down
        Matrix4f m = pose.last().pose();
        VertexConsumer paper = buffers.getBuffer(RenderType.textBackground());
        quad(paper, m, -half - 1, -1, half + 1, h + 1, LedgerScreen.PAPER_EDGE);
        quad(paper, m, -half, 0, half, h, LedgerScreen.PAPER);
        Matrix4f near = new Matrix4f(m).translate(0, 0, SpeechRenderer.WORDS_NEARER);
        float x = -half + PAD;
        for (int i = 0; i < lines.size(); i++) {
            Tells.Slip s = lines.get(i);
            float y = PAD + i * ROW;
            item(pose, buffers, mc, s, x + ICON / 2f, y + ICON / 2f - 1);
            float tx = x + ICON + GAP;
            if (s.read()) {
                font.drawInBatch(s.value(), tx, y, LedgerScreen.INK, false, near, buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
            } else {
                font.drawInBatch(unread, tx, y, LedgerScreen.FADED, false, near, buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
                float sx = tx + font.width(unread) + GAP;
                ResourceLocation skill = ResourceLocation.fromNamespaceAndPath("exile_core", "textures/gui/sprites/ledger/skill/" + s.skill() + ".png");
                sprite(buffers.getBuffer(RenderType.entityCutoutNoCull(skill)), near, sx, y - 1, sx + ICON, y - 1 + ICON);
            }
        }
        pose.popPose();
    }

    /** The line's icon, flat, centred on ({@code cx}, {@code cy}) in text space. */
    private static void item(PoseStack pose, MultiBufferSource buffers, Minecraft mc, Tells.Slip s, float cx, float cy) {
        if (s.icon().isEmpty()) return;
        pose.pushPose();
        pose.translate(cx, cy, SpeechRenderer.WORDS_NEARER);
        pose.scale(ICON, -ICON, 0.01f);   // undo text space's flip so the item stands upright
        mc.getItemRenderer().renderStatic(s.icon(), ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                pose, buffers, mc.level, 0);
        pose.popPose();
    }

    private static void sprite(VertexConsumer v, Matrix4f m, float x0, float y0, float x1, float y1) {
        corner(v, m, x0, y0, 0, 0);
        corner(v, m, x0, y1, 0, 1);
        corner(v, m, x1, y1, 1, 1);
        corner(v, m, x1, y0, 1, 0);
    }

    private static void corner(VertexConsumer v, Matrix4f m, float x, float y, float u, float t) {
        v.addVertex(m, x, y, 0).setColor(0xFFFFFFFF).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
    }

    private static void quad(VertexConsumer out, Matrix4f m, float x0, float y0, float x1, float y1, int argb) {
        out.addVertex(m, x0, y0, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x0, y1, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x1, y1, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x1, y0, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }
}
