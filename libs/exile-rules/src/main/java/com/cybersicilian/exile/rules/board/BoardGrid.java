package com.cybersicilian.exile.rules.board;

/**
 * A grid of places on a flat board standing in the world (a rack of cards, a tally slate): which place a point on the
 * board is over, and how far its rows scroll. Pure, so any mod's board can use it. Lengths are in the board's own
 * units, from its top-left corner.
 *
 * @param left the grid's left edge
 * @param top  the grid's top edge
 * @param step one place's width and height
 */
public record BoardGrid(int cols, int rows, float left, float top, float step) {
    public BoardGrid {
        if (cols < 1 || rows < 1 || step <= 0) throw new IllegalArgumentException("an empty board");
    }

    /** Places shown at once. */
    public int shown() { return cols * rows; }

    /** The place under (x, y), in reading order, or -1 off the grid. */
    public int place(float x, float y) {
        int col = (int) Math.floor((x - left) / step), row = (int) Math.floor((y - top) / step);
        return col < 0 || col >= cols || row < 0 || row >= rows ? -1 : row * cols + col;
    }

    /** The entry under (x, y) with {@code scroll} rows scrolled past, or -1 when no entry is there. */
    public int entry(float x, float y, int scroll, int entries) {
        int place = place(x, y);
        int at = scroll * cols + place;
        return place >= 0 && at < entries ? at : -1;
    }

    /** A place's left edge. */
    public float x(int place) { return left + place % cols * step; }

    /** A place's top edge. */
    public float y(int place) { return top + place / cols * step; }

    /** How many rows can be scrolled past before the last entry shows. */
    public int maxScroll(int entries) { return Math.max(0, (entries + cols - 1) / cols - rows); }

    /** {@code scroll} moved by {@code by} rows, kept in range. */
    public int scrolled(int scroll, int by, int entries) {
        return Math.max(0, Math.min(maxScroll(entries), scroll + by));
    }
}
