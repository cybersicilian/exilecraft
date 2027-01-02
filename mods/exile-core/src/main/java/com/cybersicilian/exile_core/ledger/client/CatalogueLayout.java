package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.ui.client.PanelGrid;

/** Screen pixels, with the left edge already including neighbouring inventory controls. */
record CatalogueLayout(int x, int y, int columns, int rows) {
    static final int CELL = PanelGrid.CELL, PAD = 6, FILTER_Y = PanelGrid.FILTER_Y, FOOT = PanelGrid.FOOT;
    private static final int GAP = PanelGrid.GAP;

    // Four item types and two discovery states. Wrap into two rows on a narrow inventory.
    static final int FILTERS = 6;
    private static int across(int columns) { return columns < FILTERS ? FILTERS / 2 : FILTERS; }
    private static int grid(int columns) { return FILTER_Y + CELL * (FILTERS / across(columns)) + 2; }
    int gridY() { return y + grid(columns); }

    static CatalogueLayout fit(int height, int left, int top, int bottom) {
        // Stay on the left. When the margin cannot hold three columns, open over the outer rail.
        int cols = Math.clamp((left - 2 * (GAP + PAD)) / CELL, 3, 9);
        var fit = PanelGrid.fit(height, top, bottom, grid(cols), left < 2 * (GAP + PAD) + 3 * CELL);
        if (fit == null) return null;
        int x = Math.max(GAP, left - GAP - cols * CELL - PAD * 2);
        return new CatalogueLayout(x, fit.y(), cols, fit.rows());
    }

    int width() { return columns * CELL + PAD * 2; }
    int height() { return grid(columns) + rows * CELL + FOOT; }
    int capacity() { return columns * rows; }
    int cellX(int i) { return x + PAD + i % columns * CELL; }
    int cellY(int i) { return gridY() + i / columns * CELL; }

    int filterX(int i) {
        int n = across(columns);
        return x + PAD + (2 * (i % n) + 1) * columns * CELL / (2 * n) - CELL / 2;
    }

    int filterY(int i) { return y + FILTER_Y + i / across(columns) * CELL; }

    int filter(double px, double py) {
        if (rows == 0 || py < y + FILTER_Y || py >= gridY() - 2) return -1;
        for (int i = 0; i < FILTERS; i++) {
            if (px >= filterX(i) && px < filterX(i) + CELL && py >= filterY(i) && py < filterY(i) + CELL) return i;
        }
        return -1;
    }

    enum Part { OUTSIDE, BOOK, MARKS, SEARCH, CLEAR, FILTER, CELL, PREVIOUS, NEXT, PANEL }

    Part hit(double px, double py) {
        double dx = px - x, dy = py - y;
        if (dx < 0 || dx >= width() || dy < 0 || dy >= height()) return Part.OUTSIDE;
        if (dy < 18) return dx >= width() - 20 ? Part.MARKS : Part.BOOK;
        if (dy < FILTER_Y - 1) return dx < width() - 18 ? Part.SEARCH : Part.CLEAR;
        if (filter(px, py) >= 0) return Part.FILTER;
        if (dy >= height() - FOOT) {
            if (dx < 22) return Part.PREVIOUS;
            if (dx >= width() - 22) return Part.NEXT;
        }
        return cell(px, py) >= 0 ? Part.CELL : Part.PANEL;
    }

    int cell(double px, double py) {
        double dx = px - x - PAD, dy = py - gridY();
        if (dx < 0 || dy < 0 || dx >= columns * CELL || dy >= rows * CELL) return -1;
        return (int) (dy / CELL) * columns + (int) (dx / CELL);
    }
}
