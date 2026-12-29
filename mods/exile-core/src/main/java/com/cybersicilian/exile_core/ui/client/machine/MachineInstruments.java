package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.opaque;

import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Details of the controller's face at reading distance. All dimensions are in GUI pixels. */
final class MachineInstruments {
    private MachineInstruments() {}

    /** Each engraved division is a quarter. The index stays visible with an empty or a full tank. */
    static void scale(GuiGraphics g, int x, int y, int width, float share, int tint) {
        int end = x + width;
        int tick = x + Math.round((width - 1) * Math.clamp(share, 0f, 1f));
        g.fill(x, y, end, y + 3, opaque(Dusk.SLOT_EDGE));
        if (tick > x) g.fill(x, y, tick, y + 3, opaque(tint));
        for (int i = 1; i < 4; i++) {
            int dx = x + width * i / 4;
            g.fill(dx, y + 1, dx + 1, y + 3, opaque(Dusk.SLOT));
        }
        g.fill(tick, y - 1, tick + 1, y + 4, opaque(Dusk.TEXT));
    }

    /** The same two detents as the switch on the right of a full-size plate. */
    static void lever(GuiGraphics g, Font font, int x, int y, int w, Dusk.Material material, Component label,
                      boolean run, boolean lit) {
        int ink = opaque(lit ? Dusk.GILT_HI : Dusk.TEXT);
        int metal = opaque(material.accent());
        if (lit) g.fill(x, y, x + w, y + 18, opaque(Dusk.BUTTON));
        g.fill(x + 2, y + 1, x + 14, y + 17, opaque(Dusk.SLOT));
        g.fill(x + 7, y + 3, x + 9, y + 15, opaque(Dusk.MARK));
        int slider = y + (run ? 3 : 11);
        g.fill(x + 3, slider, x + 13, slider + 4, metal);
        g.fill(x + 5, slider + 2, x + 11, slider + 3, opaque(Dusk.PANEL));
        g.drawString(font, label, x + 18, y + 5, ink, false);
    }

    /** An indicator on the selector names the actual stop, independent of colour. */
    static void selector(GuiGraphics g, int x, int y, int w, int index, int count, int accent) {
        int n = Math.min(6, count);
        int spacing = Math.clamp((w - 2) / n, 2, 6);
        int start = x + (w - n * spacing) / 2;
        for (int i = 0; i < n; i++) {
            int px = start + i * spacing;
            int height = i == index ? 2 : 1;
            g.fill(px, y - height + 1, px + spacing - 1, y + 1, opaque(i == index ? accent : Dusk.MARK));
        }
    }

    /** End a fine line with the same small boss as the face plate. */
    static void rule(GuiGraphics g, int x, int y, int w) {
        g.fill(x + 2, y, x + w - 2, y + 1, opaque(Dusk.SLOT_EDGE));
        DuskArt.diamond(g, x + 1, y, 1, opaque(Dusk.GILT_DIM));
        DuskArt.diamond(g, x + w - 2, y, 1, opaque(Dusk.GILT_DIM));
    }

    static void eye(GuiGraphics g, int x, int y, boolean lit) {
        DuskArt.bitmap(g, x, y, HudGlyph.EYE.rows(), 5, 5, opaque(lit ? Dusk.GILT_HI : Dusk.GILT));
    }
}
