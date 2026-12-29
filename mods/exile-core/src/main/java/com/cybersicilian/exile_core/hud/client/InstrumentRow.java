package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.ui.client.IconLine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Persistent figures for synced instruments; the name appears when the pointer is over the row. */
final class InstrumentRow {
    private InstrumentRow() {}

    static void draw(GuiGraphics g, int w, int h, boolean left, int top, String figure, Component name,
                     CrownLayout.Labels labels, int band) {
        Minecraft mc = Minecraft.getInstance();
        int middle = top + CrownLayout.BAND_H / 2;
        int outer = CrownLayout.outer(h, middle);
        int[] span = CrownLayout.span(w, left, outer - CrownLayout.ROW_W, outer);
        int mx = (int) (mc.mouseHandler.xpos() * w / mc.getWindow().getScreenWidth());
        int my = (int) (mc.mouseHandler.ypos() * h / mc.getWindow().getScreenHeight());
        boolean hovered = !mc.mouseHandler.isMouseGrabbed() && mx >= span[0] && mx < span[1]
                && my >= top && my < top + CrownLayout.BAND_H;
        String text = hovered || IconLine.words() ? name.getString() + ": " + figure : figure;
        float scale = 0.6f;
        if (mc.font.width(text) * scale > labels.width()) text = figure;
        int width = Math.round(mc.font.width(text) * scale);
        int x = w / 2 + (left ? -labels.offset() - width : labels.offset());
        g.pose().pushPose();
        g.pose().translate(x, labels.y(band) + 2, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(mc.font, text, 0, 0, 0xFFE8D9A8, true);
        g.pose().popPose();
    }
}
