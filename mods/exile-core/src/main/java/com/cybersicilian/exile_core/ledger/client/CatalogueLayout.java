package com.cybersicilian.exile_core.ledger.client;

/** Screen pixels, with both edges already including neighbouring inventory controls. */
record CatalogueLayout(int x, int y, int columns, int rows) {
    static final int CELL = 18, PAD = 6, FILTER_Y = 34, FOOT = 21;
    private static final int GAP = 3, TAB = 22;

    // Four item types and two discovery states. Wrap into two rows on a narrow inventory.
    static final int FILTERS = 6;
    private static int across(int columns) { return columns < FILTERS ? FILTERS / 2 : FILTERS; }
    private static int grid(int columns) { return FILTER_Y + CELL * (FILTERS / across(columns)) + 2; }
    int gridY() { return y + grid(columns); }

    static CatalogueLayout fit(int width, int height, int left, int right, int top, int bottom) {
        int before = left - GAP * 2, after = width - right - GAP * 2;
        // Keep the catalogue opposite Nearby whenever a usable grid fits there.
        int room = before >= PAD * 2 + 3 * CELL ? before : Math.max(before, after);
        int cols = Math.min(9, (room - PAD * 2) / CELL);
        int grid = grid(cols);
        // Preserve the old seven-row inventory where there is room for the filter strip.
        int available = Math.min(height - GAP * 2, Math.max(164, bottom - top) + grid - FILTER_Y - 1);
        int rows = Math.min(12, (available - grid - FOOT) / CELL);
        if (cols < 3 || rows < 3) {
            if (room < TAB || available < TAB) return null;
            cols = rows = 0;
        }
        int w = cols == 0 ? TAB : cols * CELL + PAD * 2;
        int h = rows == 0 ? TAB : rows * CELL + grid + FOOT;
        int x = before >= w ? left - GAP - w : right + GAP;
        int y = Math.clamp(rows == 0 ? top : (top + bottom - h) / 2, GAP, height - GAP - h);
        return new CatalogueLayout(x, y, cols, rows);
    }

    boolean tab() { return columns == 0; }
    boolean collapsed() { return !tab() && rows == 0; }
    CatalogueLayout fold() { return tab() ? this : new CatalogueLayout(x, y, columns, 0); }
    int width() { return tab() ? TAB : columns * CELL + PAD * 2; }
    int height() { return rows == 0 ? TAB : grid(columns) + rows * CELL + FOOT; }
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

    enum Part { OUTSIDE, BOOK, FOLD, MARKS, SEARCH, CLEAR, FILTER, CELL, PREVIOUS, NEXT, PANEL }

    Part hit(double px, double py) {
        double dx = px - x, dy = py - y;
        if (dx < 0 || dx >= width() || dy < 0 || dy >= height()) return Part.OUTSIDE;
        if (tab()) return Part.BOOK;
        if (collapsed() || dy < 18) {
            if (collapsed()) return Part.FOLD;
            if (dx >= width() - 20) return Part.MARKS;
            return dx >= width() - 36 ? Part.FOLD : Part.BOOK;
        }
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
