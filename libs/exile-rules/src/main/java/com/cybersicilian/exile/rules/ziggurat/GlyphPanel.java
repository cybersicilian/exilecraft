package com.cybersicilian.exile.rules.ziggurat;

import java.util.Random;

/**
 * The glyph trial's puzzle, Lights Out on a square panel: pressing a glyph flips it and the glyphs above, below and
 * beside it, and the panel is solved when every glyph burns. It is scrambled from the solved panel by seeded presses
 * of distinct glyphs, so it can always be solved (pressing the same glyphs again undoes it). Bigger and more
 * scrambled the higher the floor: 3x3 to floor 7, 4x4 to 16, 5x5 above.
 */
public final class GlyphPanel {
    private final int size;
    private final boolean[] lit;

    private GlyphPanel(int size, boolean[] lit) {
        this.size = size;
        this.lit = lit;
    }

    public static int size(int floor) {
        return floor < 8 ? 3 : floor < 17 ? 4 : 5;
    }

    public static int presses(int floor) {
        return Math.min(2 + floor / 3, size(floor) * size(floor) - 1);
    }

    /** A panel as it is in the world: row 0 the top row, columns left to right as you face it. */
    public static GlyphPanel of(int size, boolean[] lit) {
        if (lit.length != size * size) {
            throw new IllegalArgumentException("a " + size + "-glyph panel has " + size * size + " glyphs, not " + lit.length);
        }
        return new GlyphPanel(size, lit.clone());
    }

    /** The floor's panel as it is raised: solved, then pressed at distinct seeded glyphs until it is not. */
    public static GlyphPanel scrambled(long seed, int floor) {
        int n = size(floor);
        boolean[] all = new boolean[n * n];
        java.util.Arrays.fill(all, true);
        GlyphPanel p = new GlyphPanel(n, all);
        Random rnd = new Random(seed * 0x5DEECE66DL + floor);
        int[] order = new int[n * n];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        for (int i = order.length - 1; i > 0; i--) {
            int j = rnd.nextInt(i + 1);
            int t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        int pressed = 0;
        for (int k = 0; k < order.length && (pressed < presses(floor) || p.solved()); k++) {
            p.press(order[k] / n, order[k] % n);
            pressed++;
        }
        return p;
    }

    public int size() {
        return size;
    }

    public boolean lit(int row, int col) {
        return lit[row * size + col];
    }

    /** Flips a glyph and its orthogonal neighbours on the panel. */
    public void press(int row, int col) {
        flip(row, col);
        flip(row - 1, col);
        flip(row + 1, col);
        flip(row, col - 1);
        flip(row, col + 1);
    }

    private void flip(int row, int col) {
        if (row >= 0 && row < size && col >= 0 && col < size) {
            lit[row * size + col] = !lit[row * size + col];
        }
    }

    public boolean solved() {
        for (boolean b : lit) {
            if (!b) {
                return false;
            }
        }
        return true;
    }
}
