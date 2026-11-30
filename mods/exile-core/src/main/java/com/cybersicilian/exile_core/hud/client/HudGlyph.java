package com.cybersicilian.exile_core.hud.client;

/**
 * A 5 x 5 mark that names a HUD gauge, or an inventory control ({@code ui/client/KitButton}), without words. Each face draws it in its own ink (chalk, engraving or amber),
 * so a gauge reads as part of the instrument rather than an item icon pasted on. Rows are written top to bottom,
 * {@code #} for ink and anything else for blank.
 */
public record HudGlyph(int[] rows) {
    public static final int SIZE = 5;

    public static final HudGlyph CALORIES = of(".###.", "#####", "#.#.#", "#####", ".###.");   // a scored loaf
    public static final HudGlyph HEART = of(".#.#.", "#####", "#####", ".###.", "..#..");
    public static final HudGlyph STAMINA = of("...##", "..##.", ".####", ".##..", "##...");      // a spark
    public static final HudGlyph MANA = of("..#..", ".###.", "##.##", ".###.", "..#..");       // a cut crystal
    public static final HudGlyph FLAME = of("..#..", ".##..", ".###.", "#####", ".###.");
    public static final HudGlyph BUBBLE = of(".###.", "#..##", "#...#", "#...#", ".###.");
    public static final HudGlyph STAR = of("..#..", "..#..", "#####", ".#.#.", "#...#");
    public static final HudGlyph LUNGS = of(".#.#.", "##.##", "##.##", "##.##", ".#.#.");
    public static final HudGlyph POT = of("#####", ".###.", "#####", "#####", ".###.");      // a chamber pot, rim and belly
    public static final HudGlyph WAND = of("...##", "...##", "..#..", ".#...", "#....");      // a wand, its tip lit
    // Controls on the inventory (ui/client/KitButton).
    public static final HudGlyph SORT = of("#####", ".....", "###..", ".....", "#....");     // rows, longest first
    public static final HudGlyph EMPTY_GRID = of("#.#.#", ".....", "#.#.#", "..#..", ".###.");   // cells, then down
    public static final HudGlyph EYE = of(".....", ".###.", "##.##", ".###.", ".....");
    public static final HudGlyph EYE_SHUT = of(".....", ".....", "#####", ".#.#.", ".....");
    public static final HudGlyph BLANK = of(".....", ".....", "..#..", ".....", ".....");

    public static HudGlyph of(String... rows) {
        if (rows.length != SIZE) throw new IllegalArgumentException("a glyph has " + SIZE + " rows");
        int[] bits = new int[SIZE];
        for (int y = 0; y < SIZE; y++) {
            String r = rows[y];
            for (int x = 0; x < Math.min(SIZE, r.length()); x++) if (r.charAt(x) == '#') bits[y] |= 1 << x;
        }
        return new HudGlyph(bits);
    }

    public boolean at(int x, int y) {
        return (rows[y] & 1 << x) != 0;
    }
}
