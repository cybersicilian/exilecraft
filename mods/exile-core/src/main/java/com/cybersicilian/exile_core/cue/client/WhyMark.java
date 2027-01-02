package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * A refusal's reason (docs/diegetic-tells.md, layer 1): the brass mark of its {@link Why} over the knock, the ghosts
 * of what would answer it to its right, and, the first time the player meets that mark, its two-word name on a dusk
 * strip under it. Drawn in the pose {@link CueRenderer} sets up (facing the camera, popped and shrunk by age).
 */
final class WhyMark {
    /** The mark's half-width in blocks; a 16 px sprite at about the dial's size. */
    static final float HALF = 0.19f;
    /** The ghosts stand this far right of the mark's centre. */
    static final float GHOST_AT = 0.36f;
    static final float TEXT_SCALE = 0.011f;
    static final int PAD = 2;

    private WhyMark() {}

    static void draw(PoseStack pose, MultiBufferSource buffers, Minecraft mc, Cue.Show s, long age) {
        Why why = s.reason();
        float bob = Mth.sin(age / 260f) * 0.02f;
        pose.pushPose();
        pose.translate(0, bob, 0);
        sprite(pose.last().pose(), buffers.getBuffer(RenderType.entityCutoutNoCull(why.sprite())));
        pose.popPose();
        if (!s.items().isEmpty()) {
            pose.pushPose();
            pose.translate(GHOST_AT, 0, 0);
            CueRenderer.ghost(pose, buffers, mc, s.items(), age);
            pose.popPose();
        }
        if (s.kind() == Cue.UPGRADE) name(pose, buffers, mc.font, s.caption());
        else if (s.named()) name(pose, buffers, mc.font, Component.translatable(
                s.kind() == Cue.SNEAK_PRICE ? "exile_core.crafting.cell_short" : why.nameKey()));
    }

    /** The mark's sprite on a camera-facing square, full bright. */
    static void sprite(Matrix4f m, VertexConsumer v) {
        corner(v, m, -HALF, HALF, 0, 0);
        corner(v, m, -HALF, -HALF, 0, 1);
        corner(v, m, HALF, -HALF, 1, 1);
        corner(v, m, HALF, HALF, 1, 0);
    }

    private static void corner(VertexConsumer v, Matrix4f m, float x, float y, float u, float t) {
        v.addVertex(m, x, y, 0).setColor(0xFFFFFFFF).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0, 0, 1);
    }

    /** The mark's name under it, cream on a dusk strip with a gilt hairline, like a speech bubble's panel. */
    static void name(PoseStack pose, MultiBufferSource buffers, Font font, Component name) {
        pose.pushPose();
        pose.translate(0, -HALF - 0.05f, 0);
        pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
        Matrix4f m = pose.last().pose();
        float half = font.width(name) / 2f + PAD, top = -PAD, bottom = font.lineHeight + PAD - 2;
        VertexConsumer panel = buffers.getBuffer(RenderType.textBackground());
        quad(panel, m, -half, top, half, bottom, DuskArt.argb(Dusk.PANEL, 0xEC));
        int line = DuskArt.argb(Dusk.LINE, 0xFF);
        quad(panel, m, -half, top - 1, half, top, line);
        quad(panel, m, -half, bottom, half, bottom + 1, line);
        font.drawInBatch(name, -font.width(name) / 2f, 0, DuskArt.argb(Dusk.TEXT, 0xFF), false,
                new Matrix4f(m).translate(0, 0, SpeechRenderer.WORDS_NEARER), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void quad(VertexConsumer out, Matrix4f m, float x0, float y0, float x1, float y1, int argb) {
        out.addVertex(m, x0, y0, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x0, y1, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x1, y1, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, x1, y0, 0).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }
}
