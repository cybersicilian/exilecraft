package com.cybersicilian.exile_core.hud.client;

/**
 * Where the crown over the hotbar stands ({@link HudPlate}), free of Minecraft types so plain JUnit covers it. The
 * hotbar is vanilla's: 182 wide, centred, its top 22 from the bottom of the window.
 *
 * <p>Ian, 2026-12-10: angular wings off the hotbar that say which bar is which, a level bar, the level in a centre hex
 * with the meals and home multipliers in two triangles right of it and a diamond left of it; then "this needs to be
 * flush, geometric, and sleek". So everything sits on one grid:
 * <ul>
 *   <li><b>One angle.</b> Every slanted edge moves one pixel per row (45 degrees): the wings' ends, the hex's and
 *       the triangles' sides, the diamond, the spine's ends.</li>
 *   <li><b>One height.</b> Every bar is a band {@link #BAND_H} rows tall, bands {@link #BAND_STEP} apart; the centre
 *       pieces are two bands and the row between tall, so their tops and bottoms line up with the wings'.</li>
 *   <li><b>Flush seams.</b> Pieces that meet are parallel and one pixel apart: the hex's lower sides and the up
 *       triangle's, the two triangles, and the down triangle's outer side and the right wing's inner end
 *       ({@link #INNER}).</li>
 *   <li><b>Glyph in the tip.</b> A band's last {@link #CELL_W} columns are its cell, solid in its colour with its
 *       glyph cut in dark, inside the band's height: nothing sticks out.</li>
 * </ul>
 * Distances along a wing are from the middle of the window; heights are {@code u}, rows above the spine's top.
 */
final class CrownLayout {
    /** The spine: its top, up from the bottom of the window, its height, and its top row's reach from the middle. */
    static final int SPINE_UP = 26, SPINE_H = 3, SPINE_HALF = 90;
    static final int BAND_H = 5, BAND_STEP = BAND_H + 1;
    /** The centre pieces: two bands and the row between tall, standing on the spine. */
    static final int PIECE_H = 2 * BAND_H + 1, MID_ROW = PIECE_H / 2;
    /** The hex's reach at its middle row; the diamond's radius and centre, the triangles' centres (all from the middle). */
    static final int PLAQUE_HALF = 14, GEM_R = MID_ROW, GEM_AT = PLAQUE_HALF + 2 + GEM_R;
    static final int TRI_UP_AT = PLAQUE_HALF + MID_ROW + 2, TRI_DOWN_AT = TRI_UP_AT + PIECE_H + 1;
    /** A wing band's inner end at the spine's top, one pixel clear of the down triangle's side; its length; its cell. */
    static final int INNER = TRI_DOWN_AT + 1, BAR_W = 80, OUTER = INNER + BAR_W, CELL_W = 9, ROW_W = 40;
    /** The sweep stops here, so a tall stack of secondary bands climbs straight instead of running off the window. */
    static final int SWEEP_CAP = 40;
    /** Bands: the thin vitals' (stamina, calories), the tall vitals' (health, mana), then the secondary rows'. */
    static final int BAND_THIN = 0, BAND_BIG = 1, BAND_ROWS = 2;
    /** The off-hand slot and the attack indicator reach this far out from the hotbar's middle. */
    static final int HOTBAR_HALF = 91, HAND = 29, GAP = 4;
    static final int FIG_W = 16, FIG_H = 27, DROP_W = 6;
    /** Room for Iron's spell bar left of the figure. */
    static final int SPELLS_W = 74, MARGIN = 2;

    private CrownLayout() {}

    static int spineY(int guiH) { return guiH - SPINE_UP; }

    /**
     * The spine's row {@code k} (0 the top) reaches this far from the middle: border to border across the plate, its
     * ends on the plate's slant, so no corner of the plate is left empty.
     */
    static int spineHalf(int k) { return OUTER - k; }

    /** The centre pieces' top row, standing on the spine. */
    static int pieceY(int guiH) { return spineY(guiH) - PIECE_H; }

    /** The hex's reach on its row {@code j} (0 the top): pointed at both sides. */
    static int plaqueHalf(int j) { return PLAQUE_HALF - Math.abs(j - MID_ROW); }

    /** The diamond's reach on row {@code j}. */
    static int gemHalf(int j) { return GEM_R - Math.abs(j - MID_ROW); }

    /** A triangle's reach from its centre on row {@code j}: an up one widens going down, a down one going up. */
    static int triHalf(int j, boolean up) { return up ? j : PIECE_H - 1 - j; }

    /** Rows above the spine's top for screen row {@code y}. */
    static int u(int guiH, int y) { return spineY(guiH) - y; }

    /** How far the wing has swept out at {@code u} rows above the spine. */
    static int sweep(int u) { return Math.max(0, Math.min(u, SWEEP_CAP)); }

    /** Band {@code k}'s top row; band 0 stands on the spine. */
    static int bandY(int guiH, int k) { return spineY(guiH) - k * BAND_STEP - BAND_H; }

    /** Names need a full line each even though bands are only six pixels apart. On small
     * screens lift the whole column above the wing and quill, clear of the centre captions. */
    record Labels(int offset, int bottomY, int width) {
        int y(int line) { return bottomY - 11 * line; }

        /** Leave one fixed line for a numeric readout below this wing's names. */
        Labels aboveReadout() { return new Labels(offset, y(1), width); }
    }

    static Labels labels(int guiW, int guiH, int rows) {
        int top = blockTop(guiH, rows);
        int offset = plateHalf(guiH, top) + 5;
        int bottomY = guiH - FIG_H - 12;
        if (guiW / 2 - offset - MARGIN < 60) {
            offset = 100;
            bottomY = top - 20;
        }
        return new Labels(offset, bottomY, guiW / 2 - offset - MARGIN);
    }

    /** A secondary row's band: above the frame's top border. */
    static int rowY(int guiH, int i) { return bandY(guiH, BAND_ROWS + i) - PAD - FRAME; }

    /** Every band's tip (exclusive) on screen row {@code y}: tips stand on one slanted line. */
    static int outer(int guiH, int y) { return OUTER + sweep(u(guiH, y)); }

    /**
     * The left x and the end x (exclusive) of the pixels {@code from} to {@code to} out from the middle on one side;
     * the right half starts at the middle column, so the halves mirror about it.
     */
    static int[] span(int guiW, boolean left, int from, int to) {
        int x = spanStart(guiW, left, from, to);
        return new int[]{x, x + (to - from)};
    }

    /** Start of a span whose length is already known by the caller. */
    static int spanStart(int guiW, boolean left, int from, int to) {
        return guiW / 2 + (left ? -to : from);
    }

    /** A glyph's left x in the cell of a band whose middle row's tip is {@code tip}: upright within the slant. */
    static int glyphX(int guiW, boolean left, int tip) {
        return spanStart(guiW, left, tip - CELL_W, tip) + (CELL_W - HudGlyph.SIZE) / 2;
    }

    /**
     * The frame (Ian, 2026-12-10: "an ornate frame; and no dead space"): one plate under the vitals' bands, the centre
     * pieces and the spine, resting on the hotbar, its sides on the bands' slant {@link #PAD} past their tips, with a
     * {@link #FRAME}-pixel gilt border along its top, its slanted ends and its foot. Secondary bands stand above it.
     */
    static final int FRAME = 2, PAD = 1;
    /** The drawn ornaments' sizes ({@code textures/gui/sprites/hud/crown/}, fitted from a ChatGPT draft). */
    static final int CREST_W = 45, CREST_H = 9, FINIAL_W = 14, FINIAL_H = 15, STRIP_W = 32;

    /** The plate's top row: the border above the tall vitals' band. */
    static int plateTop(int guiH) { return bandY(guiH, BAND_BIG) - PAD - FRAME; }

    /** The plate's foot: the row on the hotbar's top edge, the border's last. */
    static int plateFoot(int guiH) { return guiH - HOTBAR_UP - 1; }

    /**
     * A wing's raised block for its {@code rows} secondary bands (0: none): the plate rises behind them on the wing's
     * slant, ROW_W wide plus its padding and border, so they stand in the frame too. Its top row.
     */
    static int blockTop(int guiH, int rows) { return rows == 0 ? plateTop(guiH) : rowY(guiH, rows - 1) - PAD - FRAME; }

    /** The block's inner edge from the middle on row {@code y}: the secondary bands' inner end, less padding and border. */
    static int blockInner(int guiH, int y) { return outer(guiH, y) - ROW_W - PAD - FRAME; }

    /** A finial's left x from the middle when its top is {@code y}: its 45-degree edge laid on the frame's slanted end. */
    static int finialAt(int guiH, int y) { return plateHalf(guiH, y) - FRAME - FINIAL_W + 1; }

    /** The hotbar's top, up from the bottom of the window. */
    static final int HOTBAR_UP = 22;

    /** How far the plate reaches from the middle on row {@code y} (exclusive): its ends keep the slant to its foot. */
    static int plateHalf(int guiH, int y) { return OUTER + PAD + FRAME + Math.max(-SPINE_H - 1, Math.min(u(guiH, y), SWEEP_CAP)); }

    /** The limb figure's left x: outside the off-hand slot. */
    static int figureX(int guiW) { return guiW / 2 - HOTBAR_HALF - HAND - GAP - FIG_W; }

    /** The first worn badge's left x: outside the attack indicator. */
    static int badgesX(int guiW) { return guiW / 2 + HOTBAR_HALF + HAND + GAP; }

    /** Where the Ledger's quill stands: over the right wing's highest band ({@code rows} secondary ones shown). */
    static int[] quill(int guiW, int guiH, int rows) {
        int top = rows == 0 ? plateTop(guiH) : rowY(guiH, rows - 1);
        return new int[]{guiW / 2 + outer(guiH, top) - 12, top};
    }

    /**
     * Where another mod's piece may stand ({@code x, y, w}; its bottom on y): left of the figure, or over the left
     * wing's second secondary band when the window is too narrow for that.
     */
    static int[] standing(int guiW, int guiH) {
        int x = figureX(guiW) - DROP_W - GAP - SPELLS_W;
        if (x >= MARGIN) return new int[]{x, guiH, SPELLS_W};
        int y = rowY(guiH, 1);
        return new int[]{guiW / 2 - outer(guiH, y), y, BAR_W};
    }
}
