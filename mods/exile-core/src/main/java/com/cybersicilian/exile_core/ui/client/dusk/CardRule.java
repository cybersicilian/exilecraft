package com.cybersicilian.exile_core.ui.client.dusk;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * A measured row after the title, so wrapping, comparison placement and Alt hit testing all see the same gap.
 * Each card owns its row. The frame supplies the final width after the font and every mod component have been measured.
 */
final class CardRule implements TooltipComponent, ClientTooltipComponent {
    private static final int PITCH = 7, KEY_GAP = 4;
    final int rank;
    final boolean hint;
    private int span;

    CardRule(int rank, boolean hint) {
        this.rank = rank;
        this.hint = hint;
    }

    void span(int width) { span = width; }

    @Override
    public int getHeight() { return hint ? 13 : rank > 0 ? 7 : 5; }

    private int keyWidth(Font font) { return hint ? font.width("Alt") + 6 : 0; }

    @Override
    public int getWidth(Font font) {
        return 14 + rank * PITCH + (hint ? keyWidth(font) + KEY_GAP : 0);
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics g) {
        int key = keyWidth(font);
        int end = x + Math.max(span, getWidth(font));
        int cy = y + getHeight() / 2 - 1; // the game already adds two pixels after the first line
        if (hint) {
            int left = end - key;
            DuskArt.box(g, left, cy - 5, key, 11, DuskArt.opaque(Dusk.GILT_DIM));
            g.fill(left + 1, cy - 4, end - 1, cy + 5, DuskArt.opaque(Dusk.SLOT));
            g.drawString(font, "Alt", left + 3, cy - 3, DuskArt.opaque(Dusk.GILT_HI), false);
            end = left - KEY_GAP;
        }
        int line = DuskArt.opaque(Dusk.LINE);
        if (rank == 0) {
            g.fill(x, cy, end, cy + 1, line);
            return;
        }
        int first = x + (end - x - (rank - 1) * PITCH) / 2;
        int last = first + (rank - 1) * PITCH;
        g.fill(x, cy, first - 4, cy + 1, line);
        g.fill(last + 5, cy, end, cy + 1, line);
        int colour = ItemRank.colour(rank);
        for (int cx = first; cx <= last; cx += PITCH) {
            DuskArt.diamond(g, cx, cy, 2, DuskArt.opaque(colour));
            g.fill(cx - 1, cy - 1, cx + 1, cy, DuskArt.shade(colour, 1.2f, 36));
            g.fill(cx, cy + 1, cx + 2, cy + 2, DuskArt.shade(colour, 0.7f, 0));
        }
    }

    /** Short leading between groups of stats, in place of a whole empty text row. */
    enum Gap implements TooltipComponent, ClientTooltipComponent {
        INSTANCE;

        @Override
        public int getHeight() { return 4; }

        @Override
        public int getWidth(Font font) { return 0; }
    }
}
