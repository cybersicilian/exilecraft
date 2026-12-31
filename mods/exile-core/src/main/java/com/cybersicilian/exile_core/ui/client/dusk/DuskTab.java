package com.cybersicilian.exile_core.ui.client.dusk;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Native-sized captions and marks at both common heights. Selection always has a physical underline. */
public final class DuskTab {
    private DuskTab() {}

    public static void draw(GuiGraphics g, Font font, int x, int y, int width, int height,
                            CivicGlyph mark, String title, String compact, boolean selected, boolean over) {
        int cx = x + width / 2, cy = y + height / 2;
        int fill = selected ? CivicStyle.FOCUS : over ? CivicStyle.ROW : CivicStyle.SURFACE;
        int text = selected ? CivicStyle.ACCENT : CivicStyle.TEXT;
        g.fill(x, y, x + width - 1, y + height, fill);
        if (selected) g.fill(x, y + height - 2, x + width - 1, y + height, text);
        else if (over) g.fill(x + 2, y + height - 2, x + width - 3, y + height - 1, CivicStyle.ACCENT);
        boolean stacked = height >= 26;
        int room = width - 4;
        String name = font.width(title) <= room ? title : compact;
        int length = font.width(name);
        if (length > room || name.isEmpty()) {
            mark.draw(g, cx - 6, cy - 6);
        } else if (stacked) {
            mark.draw(g, cx - 6, y + 1);
            g.drawString(font, name, cx - (length + 1) / 2, y + height - 12, text, false);
        } else if (length + 14 <= room) {
            int start = cx - (length + 15) / 2;
            mark.draw(g, start, cy - 6);
            g.drawString(font, name, start + 14, cy - 5, text, false);
        } else {
            g.drawString(font, name, cx - (length + 1) / 2, cy - 5, text, false);
        }
    }
}
