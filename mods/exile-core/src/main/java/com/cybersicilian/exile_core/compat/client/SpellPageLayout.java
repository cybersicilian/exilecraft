package com.cybersicilian.exile_core.compat.client;

import java.util.List;

/**
 * Coordinates for the pinned two-page Ars book, in scaled GUI pixels. The book translates its background to
 * the paper's origin before drawing. Its widgets and mouse positions remain in screen coordinates.
 */
record SpellPageLayout(int left, int top) {
    static final int PAGE_X = 154, PAGE_Y = 17, WIDTH = 117, HEIGHT = 124;
    static final int STRIP_X = 1, STRIP_WIDTH = 288, STRIP_HEIGHT = 21;
    private static final int CELL_Y = 145, CELL_W = 22, CELL_H = 20, PITCH = 24;

    static SpellPageLayout centered(int screenWidth, int screenHeight) {
        return new SpellPageLayout(screenWidth / 2 - 145, screenHeight / 2 - 94);
    }

    boolean occupiedBy(int x, int y, int width, int height) {
        int col = x - left - PAGE_X, row = y - top - PAGE_Y;
        return width > 0 && height > 0 && col < WIDTH && col + width > 0 && row < HEIGHT && row + height > 0;
    }

    int stripY() {
        return Math.max(1 - top, -25);
    }

    /** Five places per leaf, with two pixels between cells and an extra gap at the binding. */
    int cellAt(int x, int y, int offset) {
        if (y < top + CELL_Y || y >= top + CELL_Y + CELL_H) return -1;
        int col = x - left;
        boolean right = col >= 153;
        int local = col - (right ? 153 : 19);
        if (local < 0 || local >= 5 * PITCH || local % PITCH >= CELL_W) return -1;
        return offset + local / PITCH + (right ? 5 : 0);
    }

    /** The book fills empty cells on the next edit. Its spell skips those holes when creating the recipe. */
    int stepAt(int x, int y, int offset, List<?> cells) {
        int cell = cellAt(x, y, offset);
        if (cell < 0 || cell >= cells.size() || cells.get(cell) == null) return -1;
        int step = 0;
        for (int i = 0; i < cell; i++) if (cells.get(i) != null) step++;
        return step;
    }

    /** Follow the focused cell, else keep the end of a long draft in view. */
    static int start(int size, int limit, int focus) {
        int end = Math.max(0, size - limit);
        return focus < 0 ? end : Math.clamp(focus - limit / 2, 0, end);
    }
}
