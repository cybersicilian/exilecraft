package com.cybersicilian.exile_core.ui.client;

/** Align both drawers around the same centre line. Keep the nameplate tabs reachable on narrow screens. */
public record PanelGrid(int y, int rows) {
    public static final int GAP = 3, CELL = 18, FILTER_Y = 34, FOOT = 21;
    public static final int PLATE_HEIGHT = 15, PLATE_RAISE = 10;

    public static PanelGrid fit(int height, int top, int bottom, int grid, boolean overlay) {
        int first = overlay ? Math.max(0, top - PLATE_RAISE) + PLATE_HEIGHT + 2 : GAP;
        int available = Math.min(height - first - GAP, Math.max(164, bottom - top) + grid - FILTER_Y - 1);
        int rows = Math.min(12, (available - grid - FOOT) / CELL);
        if (rows < 1) return null;
        int h = grid + rows * CELL + FOOT;
        return new PanelGrid(Math.clamp((top + bottom - h) / 2, first, height - GAP - h), rows);
    }
}
