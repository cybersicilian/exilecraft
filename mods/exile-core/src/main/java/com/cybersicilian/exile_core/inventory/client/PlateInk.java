package com.cybersicilian.exile_core.inventory.client;

import static com.cybersicilian.exile_core.inventory.client.PlateLayout.*;
import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.*;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Matching brass edges keep the two buttons visually attached to the nameplate. */
final class PlateInk {
    private static final int[] BOOK = {198, 511, 273, 273, 273, 511, 16};
    private static final int[] CHEST = {511, 257, 511, 273, 257, 257, 511};
    private static final int[] LEFT = {4, 2, 1, 2, 4}, RIGHT = {1, 2, 4, 2, 1};

    private PlateInk() {}

    static void frame(GuiGraphics g, int x, int y, int w, int border, int face) {
        g.fill(x, y, x + w, y + HEIGHT, opaque(Dusk.EDGE));
        g.fill(x + 1, y + 1, x + w - 1, y + HEIGHT - 1, opaque(border));
        g.fill(x + 2, y + 2, x + w - 2, y + HEIGHT - 2, opaque(face));
    }

    static void tab(GuiGraphics g, Font font, PlateLayout b, Component label, boolean left, boolean open, boolean lit) {
        int x = b.tabX(left), y = b.y(), w = b.tabWidth();
        frame(g, x, y, w, lit ? Dusk.GILT_HI : open ? Dusk.GILT : Dusk.LINE,
                lit || open ? Dusk.BUTTON_LIT : Dusk.BUTTON);
        int ink = opaque(open || lit ? Dusk.GILT_HI : Dusk.TEXT);
        int centre = x + w / 2 + (left ? 3 : -3);
        if (b.labels()) g.drawString(font, label, centre - font.width(label) / 2, y + 4, ink, false);
        else bitmap(g, centre - 4, y + 4, left ? BOOK : CHEST, 9, 7, ink);
        bitmap(g, left ? x + 4 : x + w - 7, y + 5, left != open ? LEFT : RIGHT, 3, 5, ink);
    }
}
