package com.cybersicilian.exile_wilderness.client;

import static com.cybersicilian.exile_wilderness.client.AtlasScreen.FADED_INK;
import static com.cybersicilian.exile_wilderness.client.AtlasScreen.INK;
import static com.cybersicilian.exile_wilderness.client.AtlasScreen.PAGE;
import static com.cybersicilian.exile_wilderness.client.AtlasScreen.RED_INK;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** The open atlas plate's compass rose and scale bar ({@link AtlasScreen}). */
final class AtlasFurniture {
    private AtlasFurniture() {
    }

    /** An eight-point compass rose with north in red. */
    static void rose(GuiGraphics g, Font font, int x, int y) {
        for (int i = 1; i <= 9; i++) { // the long points taper from the centre
            int w = i < 4 ? 1 : 0;
            g.fill(x - w, y - i - 1, x + 1 + w, y - i, RED_INK);
            g.fill(x - w, y + i, x + 1 + w, y + i + 1, INK);
            g.fill(x + i, y - w, x + i + 1, y + 1 + w, INK);
            g.fill(x - i - 1, y - w, x - i, y + 1 + w, INK);
        }
        for (int i = 1; i <= 4; i++) { // the short diagonals
            g.fill(x + i, y + i, x + i + 1, y + i + 1, FADED_INK);
            g.fill(x - i, y + i, x - i + 1, y + i + 1, FADED_INK);
            g.fill(x + i, y - i, x + i + 1, y - i + 1, FADED_INK);
            g.fill(x - i, y - i, x - i + 1, y - i + 1, FADED_INK);
        }
        g.fill(x - 1, y - 1, x + 2, y + 2, PAGE);
        g.fill(x, y, x + 1, y + 1, INK);
        g.drawString(font, "N", x - font.width("N") / 2 + 1, y - 20, RED_INK, false);
    }

    /** Four alternate segments of a round number of blocks, about 24 pixels each, at the plate {@code p}'s foot. */
    static void scaleBar(GuiGraphics g, Font font, int[] p, float ppb) {
        int blocks = 16;
        while (blocks * ppb < 22) {
            blocks *= 2;
        }
        int seg = Math.round(blocks * ppb);
        int x1 = p[2] - 8;
        int x0 = x1 - seg * 4;
        int y = p[3] - 12;
        g.fill(x0 - 3, y - 11, x1 + 4, y + 7, 0xD8E9DDBA);
        for (int i = 0; i < 4; i++) {
            g.fill(x0 + i * seg, y, x0 + (i + 1) * seg, y + 3, i % 2 == 0 ? INK : PAGE);
        }
        g.renderOutline(x0 - 1, y - 1, seg * 4 + 2, 5, INK);
        small(g, font, "0", x0 - 1, y - 8);
        String total = Component.translatable("screen.exile_wilderness.atlas.blocks", blocks * 4).getString();
        small(g, font, total, x1 - Math.round(font.width(total) * 0.6f) + 1, y - 8);
    }

    private static void small(GuiGraphics g, Font font, String s, int x, int y) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(0.6f, 0.6f, 1);
        g.drawString(font, s, 0, 0, INK, false);
        pose.popPose();
    }
}
