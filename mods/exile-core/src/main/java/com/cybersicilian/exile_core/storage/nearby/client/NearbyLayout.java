package com.cybersicilian.exile_core.storage.nearby.client;

import com.cybersicilian.exile_core.ledger.client.InventoryFilters;
import com.cybersicilian.exile_core.ui.client.InventoryViews.Shelf;
import com.cybersicilian.exile_core.vanity.VanityLayout;

/** One geometry for drawing, scrolling and hit testing. The backpack reserves its settings rail in the shelf. */
record NearbyLayout(int x, int y, int width, int rows) {
    static final int CELL = 18, GRID = 46, FOOT = 20;
    private static final int GAP = 2;
    static NearbyLayout fit(int width, int height, int right, int top, Shelf shelf) {
        if (shelf != null) {
            int y = shelf.y() + GAP;
            int rows = Math.min(6, (height - GAP - y - GRID - FOOT) / CELL);
            if (rows > 0 && y >= 0 && shelf.x() + VanityLayout.STRIP_WIDTH <= width) {
                return new NearbyLayout(shelf.x(), y, VanityLayout.STRIP_WIDTH, rows);
            }
        }
        // Vanilla has no strip. A very short window can also have more room alongside than below.
        int rows = Math.min(6, (height - 2 * GAP - GRID - FOOT) / CELL);
        if (rows < 1 || right + GAP + 104 > width) return null;
        return new NearbyLayout(right + GAP, Math.clamp(top + 2, GAP, height - GAP - GRID - FOOT - rows * CELL), 104, rows);
    }

    int columns() { return (width - 12) / CELL; }
    int height() { return GRID + rows * CELL + FOOT; }
    int gridX() { return x + (width - columns() * CELL) / 2; }
    int gridY() { return y + GRID; }
    int buttonY() { return y + height() - 18; }
    int filterSize() { return (width - 10) / InventoryFilters.COUNT; }
    int filterX(int i) { return x + 5 + i * filterSize(); }
    int filterY() { return y + 31; }
    int totalRows(int count) { return Math.ceilDiv(count, columns()); }
    int clamp(int scroll, int count) { return Math.clamp(scroll, 0, Math.max(0, totalRows(count) - rows)); }

    boolean contains(double mx, double my) {
        return mx >= x && mx < x + width && my >= y && my < y + height();
    }
    boolean star(double mx, double my) {
        return contains(mx, my) && my < y + 16 && mx >= x + width - 20;
    }
    boolean search(double mx, double my) {
        return contains(mx, my) && my >= y + 16 && my < y + 30;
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
