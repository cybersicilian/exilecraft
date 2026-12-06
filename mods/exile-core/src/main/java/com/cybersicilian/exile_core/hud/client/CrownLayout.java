package com.cybersicilian.exile_core.hud.client;

/**
 * Where the crown over the hotbar stands ({@link HudPlate}), free of Minecraft types so plain JUnit covers it. The
 * hotbar is vanilla's: 182 wide, centred, its top 22 from the bottom of the window.
 */
final class CrownLayout {
    /** A half of the crown: its bar's width, and how far its inner end stands from the middle. */
    static final int BAR_W = 85, INNER = 6, OUTER = INNER + BAR_W;
    static final int BIG_H = 5, THIN_H = 2;
    /** The big bar's and the thin line's tops, up from the bottom of the window; a clear row between their glyphs. */
    static final int BIG_UP = 34, THIN_UP = 26;
    /**
     * A vital's bar: the half less its glyph at the outer end, so the vitals' glyphs stand in one column with the
     * secondary rows' ({@link #rowGlyphX}).
     */
    static final int GLYPH_ROOM = HudGlyph.SIZE + 2, VITAL_W = BAR_W - GLYPH_ROOM;
    /** A secondary row: a glyph and a short line, stacked upward. */
    static final int ROW_H = 7, ROW_W = 38, ROW_INNER = OUTER - 7 - ROW_W, ROWS_UP = 42;
    /** The off-hand slot and the attack indicator reach this far out from the hotbar's middle. */
    static final int HOTBAR_HALF = 91, HAND = 29, GAP = 4;
    static final int FIG_W = 16, FIG_H = 27, DROP_W = 6;
    /** Room for Iron's spell bar left of the figure. */
    static final int SPELLS_W = 74, MARGIN = 2;

    private CrownLayout() {}

    /** The left x of a bar {@code w} wide on {@code side}, its outer end level with the others'. */
    static int barX(int guiW, boolean left) { return left ? guiW / 2 - OUTER : guiW / 2 + INNER; }

    /** A vital bar's left x on its half, inside its glyph. */
    static int vitalX(int guiW, boolean left) { return left ? guiW / 2 - OUTER + GLYPH_ROOM : guiW / 2 + INNER; }

    /** A vital's glyph top, centred on its bar ({@code big}: the tall one, else the thin line). */
    static int vitalGlyphY(int guiH, boolean big) {
        return big ? bigY(guiH) + (BIG_H - HudGlyph.SIZE) / 2 : thinY(guiH) + (THIN_H - HudGlyph.SIZE) / 2;
    }

    static int bigY(int guiH) { return guiH - BIG_UP; }

    static int thinY(int guiH) { return guiH - THIN_UP; }

    /** The top of secondary row {@code i}, 0 nearest the bars. */
    static int rowY(int guiH, int i) { return guiH - ROWS_UP - i * ROW_H; }

    /** A secondary row's glyph x and line x: the glyph at the outer end. */
    static int rowGlyphX(int guiW, boolean left) { return left ? guiW / 2 - OUTER : guiW / 2 + OUTER - HudGlyph.SIZE; }

    static int rowLineX(int guiW, boolean left) { return left ? guiW / 2 - OUTER + 7 : guiW / 2 + ROW_INNER; }

    /** The limb figure's left x: outside the off-hand slot. */
    static int figureX(int guiW) { return guiW / 2 - HOTBAR_HALF - HAND - GAP - FIG_W; }

    /** The first worn badge's left x: outside the attack indicator. */
    static int badgesX(int guiW) { return guiW / 2 + HOTBAR_HALF + HAND + GAP; }

    /**
     * Where another mod's piece may stand ({@code x, y, w}; its bottom on y): left of the figure, or on the crown's
     * left half when the window is too narrow for that.
     */
    static int[] standing(int guiW, int guiH) {
        int x = figureX(guiW) - DROP_W - GAP - SPELLS_W;
        return x >= MARGIN ? new int[]{x, guiH, SPELLS_W}
                : new int[]{guiW / 2 - OUTER, guiH - ROWS_UP - ROW_H, BAR_W};
    }
}
