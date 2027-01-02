package com.cybersicilian.exile_core.storage.nearby.client;

import com.cybersicilian.exile_core.ledger.client.InventoryFilters;
import com.cybersicilian.exile_core.ui.client.PanelGrid;

/** The outer right rail, past cosmetics and backpack controls. Use the screen edge on narrow windows. */
record NearbyLayout(int x, int y, int width, int rows) {
    static final int CELL = PanelGrid.CELL, GRID = PanelGrid.FILTER_Y + CELL + 2, FOOT = PanelGrid.FOOT;
    private static final int GAP = PanelGrid.GAP;

    static NearbyLayout fit(int width, int height, int right, int top, int bottom) {
        int room = width - right - 2 * GAP;
        int w = room >= 120 ? 120 : room >= 104 ? 104 : 89;
        var fit = PanelGrid.fit(height, top, bottom, GRID, room < w);
        return fit == null ? null : new NearbyLayout(Math.min(right + GAP, width - GAP - w), fit.y(), w, fit.rows());
    }

    int columns() { return (width - 12) / CELL; }
    int height() { return GRID + rows * CELL + FOOT; }
    int gridX() { return x + (width - columns() * CELL) / 2; }
    int gridY() { return y + GRID; }
    int buttonY() { return y + height() - 18; }
    int filterSize() { return (width - 10) / InventoryFilters.COUNT; }
    int filterX(int i) { return x + (width - InventoryFilters.COUNT * filterSize()) / 2 + i * filterSize(); }
    int filterY() { return y + PanelGrid.FILTER_Y; }
    int totalRows(int count) { return Math.ceilDiv(count, columns()); }
    int clamp(int scroll, int count) { return Math.clamp(scroll, 0, Math.max(0, totalRows(count) - rows)); }

    boolean contains(double mx, double my) {
        return mx >= x && mx < x + width && my >= y && my < y + height();
    }
    boolean star(double mx, double my) {
        return contains(mx, my) && my < y + 18 && mx >= x + width - 20;
    }
    boolean search(double mx, double my) {
        return contains(mx, my) && my >= y + 18 && my < y + PanelGrid.FILTER_Y - 1;
    }
    boolean clear(double mx, double my) {
        return search(mx, my) && mx >= x + width - 18;
    }
    boolean button(double mx, double my) {
        return mx >= x + 6 && mx < x + width - 6 && my >= buttonY() && my < buttonY() + 13;
    }
    int filter(double mx, double my) {
        if (my < filterY() || my >= filterY() + filterSize() || mx < filterX(0) || mx >= filterX(InventoryFilters.COUNT)) return -1;
        return (int) (mx - filterX(0)) / filterSize();
    }
    int cell(double mx, double my) {
        double dx = mx - gridX(), dy = my - gridY();
        if (dx < 0 || dy < 0 || dx >= columns() * CELL || dy >= rows * CELL) return -1;
        return (int) dy / CELL * columns() + (int) dx / CELL;
    }
}
