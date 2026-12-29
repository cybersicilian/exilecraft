package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;

import com.cybersicilian.exile_core.bestiary.client.BestiaryPage.Hot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** How far a Ledger list is scrolled: the wheel over the list moves it, and so do the arrows at its foot. */
public final class ListScroll {
    private static final int WHEEL = 3;

    private int offset, most, x, y, w, h;

    /** Back to the first row. */
    public void home() { offset = 0; }

    void page(int delta) { offset = Math.clamp(offset + delta, 0, most); }

    /** Keep a keyboard-selected row visible without moving a list that already shows it. */
    public void reveal(int row, int rows) {
        if (row < offset) offset = row;
        else if (row >= offset + rows) offset = row - rows + 1;
    }

    /** The first row to draw of {@code n}, when {@code rows} fit in the box the list fills; the wheel answers in that box. */
    public int from(int n, int rows, int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        most = Math.max(0, n - Math.max(1, rows));
        return offset = Math.max(0, Math.min(offset, most));
    }

    /** The arrows, each drawn only when there is more that way, moving {@code step} rows. */
    public void arrows(GuiGraphics g, Font font, int x, int y, int step, Hot hot) {
        if (offset > 0) arrow(g, font, "▲", x, y, -step, hot);
        if (offset < most) arrow(g, font, "▼", x + 24, y, step, hot);
    }

    private void arrow(GuiGraphics g, Font font, String mark, int x, int y, int by, Hot hot) {
        LedgerInk.text(g, font, Component.literal(mark), x, y, FADED);
        hot.add(x - 2, y - 1, 20, 10, () -> offset += by, null);
    }

    /** Whether the list took the wheel. */
    public boolean scrolled(double mx, double my, double dy) {
        if (most == 0 || mx < x || mx >= x + w || my < y || my >= y + h) return false;
        offset -= (int) Math.signum(dy) * WHEEL;
        return true;
    }
}
