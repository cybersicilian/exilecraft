package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.TownInk.*;

import net.minecraft.client.gui.GuiGraphics;

/** Paint, material and building tools share their geometry with the input handler. */
record PlanningShelf(int x, int y, int slots, int step, int height, int pad) {
    static final int CELL = 20, PAD = 3;

    static PlanningShelf tools(int width, int y, int slots) {
        return new PlanningShelf((width - slots * CELL) / 2 - PAD, y, slots, CELL, CELL, PAD);
    }

    int right() { return x + slots * step + 2 * pad; }
    int bottom() { return y + height + 2 * pad; }
    int left(int slot) { return x + pad + slot * step; }
    int top() { return y + pad; }

    boolean contains(double mx, double my) {
        return mx >= x && mx < right() && my >= y && my < bottom();
    }

    int hit(double mx, double my) {
        if (my < top() || my >= top() + height || mx < left(0) || mx >= left(slots)) return -1;
        return (int) ((mx - left(0)) / step);
    }

    void panel(GuiGraphics g) {
        g.fill(x, y, right(), bottom(), BG);
        g.renderOutline(x, y, right() - x, bottom() - y, SEAM);
    }

    void slot(GuiGraphics g, int i, boolean current, boolean over) {
        int l = left(i), t = top();
        g.fill(l, t, l + step - 1, t + height, current ? SELECT : over ? HEAD : BED);
        if (over || current) g.renderOutline(l, t, step - 1, height, current ? GOLD : INK);
        if (current) {
            // The tab and line distinguish a latched tool even in monochrome.
            int m = l + step / 2;
            g.fill(m - 4, t, m + 4, t + 2, GOLD);
            g.fill(m - 2, t + 2, m + 2, t + 3, GOLD);
        }
    }

    static void shortage(GuiGraphics g, int right, int bottom) {
        g.fill(right - 7, bottom - 7, right, bottom, 0xFF541E19);
        g.fill(right - 6, bottom - 4, right - 1, bottom - 3, 0xFFFFE7BB);
    }
}
