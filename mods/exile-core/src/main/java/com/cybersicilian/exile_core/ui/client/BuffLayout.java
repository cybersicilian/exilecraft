package com.cybersicilian.exile_core.ui.client;

/**
 * Where the buff tray ({@link BuffTray}) goes and how its cells are laid out, in screen pixels: a row under the
 * inventory's panel when there is room, else a column right of everything on the right, else one left of everything on
 * the left. With no room for all, the place that holds the most, its last cell counting the rest.
 */
public record BuffLayout(int x, int y, int cols, int rows, int cells) {
    /** A cell is a well with its time under it and a gap to the next; the tray's edge around them. */
    public static final int WELL = 20, TEXT = 8, SPACE = 2, CELL_W = WELL + SPACE, CELL_H = WELL + TEXT + SPACE, PAD = 3;

    /** The inventory's panel, in screen pixels. */
    public record Panel(int x, int y, int width, int height) {}

    /** What the tray keeps clear of the panel, and of the screen's foot (a recipe viewer's search bar). */
    public static final int GAP = 1, FOOT = 21;

    /**
     * The tray for {@code n} buffs beside a panel of this rectangle (its bottom including any tabs under it), clear of
     * what reaches from {@code left} to {@code right} about it. Null with no buffs, or no room for one.
     */
    public static BuffLayout of(int n, Panel panel, int left, int right, int screenW, int screenH) {
        if (n <= 0) return null;
        int bottom = panel.y() + panel.height(), centre = panel.x() + panel.width() / 2;
        int cols = Math.min(n, fit(panel.width(), CELL_W));
        int rows = cols == 0 ? 0 : Math.min((n + cols - 1) / cols, fitRows(screenH - FOOT - bottom - GAP));
        BuffLayout below = make(n, bottom + GAP, cols, rows);
        if (below != null) below = below.at(centre - below.width() / 2);
        BuffLayout beside = column(n, panel, screenW - right - GAP);
        if (beside != null) beside = beside.at(right + GAP);
        BuffLayout before = column(n, panel, left - GAP);
        if (before != null) before = before.at(left - GAP - before.width());
        return more(more(below, beside), before);
    }

    /** A block of columns down the panel's height, in a space {@code room} wide. */
    private static BuffLayout column(int n, Panel panel, int room) {
        int rows = Math.min(n, fitRows(panel.height()));
        int cols = rows == 0 ? 0 : Math.min((n + rows - 1) / rows, fit(room, CELL_W));
        return make(n, panel.y(), cols, rows);
    }

    private static int fit(int room, int cell) { return Math.max(0, (room - 2 * PAD) / cell); }

    /** The last row needs no gap under it. */
    private static int fitRows(int room) { return fit(room + SPACE, CELL_H); }

    private static BuffLayout make(int n, int y, int cols, int rows) {
        return cols * rows == 0 ? null : new BuffLayout(0, y, cols, rows, Math.min(n, cols * rows));
    }

    private static BuffLayout more(BuffLayout a, BuffLayout b) {
        return a == null || b != null && b.cells > a.cells ? b : a;
    }

    private BuffLayout at(int x) { return new BuffLayout(x, y, cols, rows, cells); }

    public int width() { return cols * CELL_W + 2 * PAD; }

    public int height() { return rows * CELL_H + 2 * PAD - SPACE; }

    public int cellX(int i) { return x + PAD + i % cols * CELL_W; }

    public int cellY(int i) { return y + PAD + i / cols * CELL_H; }

    /** The cell under the point, or -1. */
    public int cellAt(double px, double py) {
        int col = (int) Math.floor((px - x - PAD) / CELL_W), row = (int) Math.floor((py - y - PAD) / CELL_H);
        int i = row * cols + col;
        return col < 0 || col >= cols || row < 0 || i >= cells ? -1 : i;
    }

    /** A buff's time in at most three characters: seconds under a minute, then minutes, then hours and days. */
    public static String time(int ticks, float tickRate) {
        int s = Math.max(0, Math.round(ticks / Math.max(tickRate, 1f)));
        if (s < 60) return s + "s";
        if (s < 60 * 60) return s / 60 + "m";
        return s < 100 * 60 * 60 ? s / 3600 + "h" : Math.min(99, s / 86400) + "d";
    }
}
