package com.cybersicilian.exile_core.ui.client.dusk;

import net.minecraft.client.gui.GuiGraphics;

/** Original two-ink artwork on the native GUI grid. Decoded once, shared across screens. */
public final class PixelMark {
    public static final int SIZE = 11;
    private final int[] body = new int[SIZE], highlight = new int[SIZE];
    private final int ink, light;

    public PixelMark(int ink, int light, String... rows) {
        if (rows.length != SIZE) throw new IllegalArgumentException("Mark height");
        this.ink = DuskArt.opaque(ink);
        this.light = DuskArt.opaque(light);
        for (int y = 0; y < SIZE; y++) {
            if (rows[y].length() != SIZE) throw new IllegalArgumentException("Mark width at row " + y);
            for (int x = 0; x < SIZE; x++) {
                switch (rows[y].charAt(x)) {
                    case '#' -> body[y] |= 1 << x;
                    case '+' -> highlight[y] |= 1 << x;
                    case '.' -> { }
                    default -> throw new IllegalArgumentException("Unknown ink");
                }
            }
        }
    }

    public void draw(GuiGraphics g, int x, int y) {
        DuskArt.bitmap(g, x, y, body, SIZE, SIZE, ink);
        DuskArt.bitmap(g, x, y, highlight, SIZE, SIZE, light);
    }
}
