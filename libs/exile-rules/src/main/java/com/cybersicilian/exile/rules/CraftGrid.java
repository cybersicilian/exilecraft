package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * A crafting grid whose cells are bought one at a time (design bible: Crafting, the grid). Cells live on a 6x6
 * board; a grid starts with the 2x2 in the top-left corner, grows only into cells next to ones it owns, and never
 * past its station's ring cap. A recipe fits when its shape, slid anywhere on the board (and mirrored, as vanilla
 * allows), lands only on owned cells. So the cells you choose decide the shapes you can craft.
 */
public final class CraftGrid {
    public static final int MAX = 6;
    /** Your own grid (the inventory's): ring 1 at the start, and perks open whole rings up to {@link #HAND_MAX}. */
    public static final int HAND_START = 1, HAND_MAX = 3;
    /**
     * The Sophisticated Backpacks crafting upgrade (Ian 2026-11-28, #96): a whole square, 2x2 as made and 4x4 once
     * upgraded. It buys no cells; {@link #square} is its grid.
     */
    public static final int BACKPACK_START = 2, BACKPACK_MAX = 4;
    /** Crafting by hand takes time (Ian 2026-11-29): a moment to start, and a little more for each ingredient. */
    public static final int HAND_BASE_TICKS = 6, HAND_TICKS_PER_INGREDIENT = 4;
    /**
     * A cell of ring 4, 5 or 6 also asks for the station's skill at 20, 45 or 70 (design bible: Crafting, "What a cell
     * costs"); rings 1-3 ask for none. Index = ring.
     */
    private static final int[] RING_SKILL = {0, 0, 0, 0, 20, 45, 70};

    /** The station skill level a cell of this ring needs (0 for none). */
    public static int ringSkill(int ring) { return RING_SKILL[Math.max(0, Math.min(MAX, ring))]; }

    private long cells; // bit (row * MAX + col)
    private final int ringCap;

    /** A fresh grid: the starting 2x2, capped at {@code ringCap} (1 for the player's own grid, up to 6). */
    public CraftGrid(int ringCap) {
        if (ringCap < 1 || ringCap > MAX) throw new IllegalArgumentException("ring cap 1..6");
        this.ringCap = ringCap;
        int start = Math.min(2, ringCap);
        for (int r = 0; r < start; r++) for (int c = 0; c < start; c++) cells |= bit(r, c);
    }

    public CraftGrid(int ringCap, long cells) { this.ringCap = ringCap; this.cells = cells; }

    private static long bit(int r, int c) { return 1L << (r * MAX + c); }

    public long bits() { return cells; }

    public int ringCap() { return ringCap; }

    public boolean owns(int r, int c) { return r >= 0 && c >= 0 && r < MAX && c < MAX && (cells & bit(r, c)) != 0; }

    public int size() { return Long.bitCount(cells); }

    /** How long your own grid takes to make a recipe of {@code ingredients} items, in ticks (10 for one, 42 for nine). */
    public static int handTicks(int ingredients) {
        return HAND_BASE_TICKS + HAND_TICKS_PER_INGREDIENT * Math.max(1, ingredients);
    }

    /** The ring a cell belongs to: ring n is the cells of the n x n square that are not in the (n-1) x (n-1). */
    public static int ringOf(int r, int c) { return Math.max(r, c) + 1; }

    /** The highest ring the grid has any cell in. */
    public int ring() {
        int ring = 0;
        for (int r = 0; r < MAX; r++) for (int c = 0; c < MAX; c++) if (owns(r, c)) ring = Math.max(ring, ringOf(r, c));
        return ring;
    }

    /** Whether the cell can be bought now: inside the cap, not owned, and beside an owned cell. */
    public boolean canBuy(int r, int c) {
        if (r < 0 || c < 0 || r >= MAX || c >= MAX || owns(r, c) || ringOf(r, c) > ringCap) return false;
        return owns(r - 1, c) || owns(r + 1, c) || owns(r, c - 1) || owns(r, c + 1);
    }

    public boolean buy(int r, int c) {
        if (!canBuy(r, c)) return false;
        cells |= bit(r, c);
        return true;
    }

    public List<int[]> buyable() {
        List<int[]> out = new ArrayList<>();
        for (int r = 0; r < MAX; r++) for (int c = 0; c < MAX; c++) if (canBuy(r, c)) out.add(new int[]{r, c});
        return out;
    }

    /**
     * Where a recipe shape fits, as {row, col, mirrored(0/1)}, or null. {@code shape} rows are strings, a space
     * meaning an empty slot, as in vanilla recipe patterns.
     */
    public int[] fit(String[] shape) {
        int h = shape.length, w = 0;
        for (String row : shape) w = Math.max(w, row.length());
        for (int m = 0; m < 2; m++) {
            for (int r0 = 0; r0 + h <= MAX; r0++) {
                for (int c0 = 0; c0 + w <= MAX; c0++) {
                    if (fitsAt(shape, w, r0, c0, m == 1)) return new int[]{r0, c0, m};
                }
            }
        }
        return null;
    }

    public boolean fits(String[] shape) { return fit(shape) != null; }

    private boolean fitsAt(String[] shape, int w, int r0, int c0, boolean mirror) {
        for (int r = 0; r < shape.length; r++) {
            for (int c = 0; c < shape[r].length(); c++) {
                if (shape[r].charAt(c) == ' ') continue;
                int col = mirror ? c0 + (w - 1 - c) : c0 + c;
                if (!owns(r0 + r, col)) return false;
            }
        }
        return true;
    }

    /**
     * Where each filled slot of a shape lands when laid on the grid, as {row, col} in the shape's own reading order
     * (row by row, left to right, spaces skipped), or null when the shape does not fit. A station lays a recipe card's
     * ingredients out with this.
     */
    public List<int[]> place(String[] shape) {
        int[] at = fit(shape);
        if (at == null) return null;
        int w = 0;
        for (String row : shape) w = Math.max(w, row.length());
        List<int[]> out = new ArrayList<>();
        for (int r = 0; r < shape.length; r++) {
            for (int c = 0; c < shape[r].length(); c++) {
                if (shape[r].charAt(c) == ' ') continue;
                out.add(new int[]{at[0] + r, at[2] == 1 ? at[1] + (w - 1 - c) : at[1] + c});
            }
        }
        return out;
    }

    /** The owned cells as {row, col}, row by row: where a shapeless recipe's ingredients go, in order. */
    public List<int[]> ownedCells() {
        List<int[]> out = new ArrayList<>();
        for (int r = 0; r < MAX; r++) for (int c = 0; c < MAX; c++) if (owns(r, c)) out.add(new int[]{r, c});
        return out;
    }

    /** Your own grid's ring with {@code granted} rings from perks (Construction's carpentry, 2026-11-29). */
    public static int handRing(int granted) {
        return Math.min(HAND_MAX, HAND_START + Math.max(0, granted));
    }

    /** The backpack crafting upgrade's side: {@link #BACKPACK_START}, or {@link #BACKPACK_MAX} once upgraded. */
    public static int backpackRing(boolean upgraded) { return upgraded ? BACKPACK_MAX : BACKPACK_START; }

    /** A grid that owns its whole {@code n} x {@code n} square, capped there: a fixed grid such as the backpack's. */
    public static CraftGrid square(int n) {
        if (n < 1 || n > MAX) throw new IllegalArgumentException("side 1..6");
        long bits = 0;
        for (int r = 0; r < n; r++) for (int c = 0; c < n; c++) bits |= bit(r, c);
        return new CraftGrid(n, bits);
    }

    /** The cells a fresh grid of this cap starts with: the starting 2x2 (or 1x1). */
    public static long startBits(int ringCap) { return new CraftGrid(ringCap).bits(); }

    /** Cells in a ring: ring n holds 2n - 1. The full 6x6 is 36 cells. */
    public static int cellsInRing(int n) { return 2 * n - 1; }
}
