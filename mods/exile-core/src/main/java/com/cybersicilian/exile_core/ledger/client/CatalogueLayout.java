package com.cybersicilian.exile_core.ledger.client;

/** Screen pixels, with both edges already including neighbouring inventory controls. */
record CatalogueLayout(int x, int y, int columns, int rows) {
    static final int CELL = 18, PAD = 6, GRID = 35, FOOT = 21;
    private static final int GAP = 3, TAB = 22;

    static CatalogueLayout fit(int width, int height, int left, int right, int top, int bottom) {
        int before = left - GAP * 2, after = width - right - GAP * 2;
        int room = Math.max(before, after);
        int cols = Math.min(9, (room - PAD * 2) / CELL);
        int available = Math.min(height - GAP * 2, Math.max(164, bottom - top));
        int rows = Math.min(12, (available - GRID - FOOT) / CELL);
        if (cols < 3 || rows < 3) {
            if (room < TAB || available < TAB) return null;
            cols = rows = 0;
        }
        int w = cols == 0 ? TAB : cols * CELL + PAD * 2;
        int h = rows == 0 ? TAB : rows * CELL + GRID + FOOT;
        int x = before >= w ? left - GAP - w : right + GAP;
        int y = Math.clamp(rows == 0 ? top : (top + bottom - h) / 2, GAP, height - GAP - h);
        return new CatalogueLayout(x, y, cols, rows);
    }

    boolean tab() { return columns == 0; }
    int width() { return tab() ? TAB : columns * CELL + PAD * 2; }
    int height() { return tab() ? TAB : GRID + rows * CELL + FOOT; }
    int capacity() { return columns * rows; }
    int cellX(int i) { return x + PAD + i % columns * CELL; }
    int cellY(int i) { return y + GRID + i / columns * CELL; }

    enum Part { OUTSIDE, BOOK, MARKS, SEARCH, CLEAR, CELL, PREVIOUS, NEXT, PANEL }

    Part hit(double px, double py) {
        double dx = px - x, dy = py - y;
        if (dx < 0 || dx >= width() || dy < 0 || dy >= height()) return Part.OUTSIDE;
        if (tab()) return Part.BOOK;
        if (dy < 18) return dx < width() - 20 ? Part.BOOK : Part.MARKS;
        if (dy < GRID - 2) return dx < width() - 18 ? Part.SEARCH : Part.CLEAR;
        if (dy >= height() - FOOT) {
            if (dx < 22) return Part.PREVIOUS;
            if (dx >= width() - 22) return Part.NEXT;
        }
        return cell(px, py) >= 0 ? Part.CELL : Part.PANEL;
    }

    int cell(double px, double py) {
        double dx = px - x - PAD, dy = py - y - GRID;
        if (dx < 0 || dy < 0 || dx >= columns * CELL || dy >= rows * CELL) return -1;
        return (int) (dy / CELL) * columns + (int) (dx / CELL);
    }
}
