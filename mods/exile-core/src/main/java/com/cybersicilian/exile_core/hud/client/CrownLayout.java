package com.cybersicilian.exile_core.hud.client;

/**
 * Where the crown over the hotbar stands ({@link HudPlate}), free of Minecraft types so plain JUnit covers it. The
 * hotbar is vanilla's: 182 wide, centred, its top 22 from the bottom of the window.
 *
 * <p>Ian, 2026-12-10: "angular wings off of the hotbar that also clearly indicate which bar is which", with the XP bar
 * showing the character level. So the crown is a spine and two wings:
 * <ul>
 *   <li><b>The spine</b>: the level's bar across the hotbar's top, its ends cut at a slant, the level in a pointed
 *       plaque standing on its middle.</li>
 *   <li><b>The wings</b>: every bar above it is a feather, a slanted band whose rows lean outward as they rise, one
 *       pixel per row ({@link #sweep}), so each half rises from the spine and flares out past the hotbar's end. A
 *       feather ends at its outer tip in a socket holding its glyph, which names it.</li>
 * </ul>
 * Distances along a wing are measured from the middle of the window ({@code cx}); heights as {@code u}, the rows above
 * the spine's top. {@link #span} turns one row of a feather into its pixels on either side.
 */
final class CrownLayout {
    /** The spine: its top, up from the bottom of the window, its height, and its top row's reach from the middle. */
    static final int SPINE_UP = 26, SPINE_H = 3, SPINE_HALF = 90;
    /** The level's plaque on the spine: a hexagon pointed at both sides, standing on the spine's top. */
    static final int PLAQUE_W = 29, PLAQUE_H = 11, PLAQUE_HALF = PLAQUE_W / 2;
    /**
     * The level's companions on the spine, in the plaque's rows (Ian, 2026-12-10): right of it two flat triangles, one
     * pointing up and one down, interlocked, holding the meals and home XP multipliers; left of it a diamond holding
     * how many level-up drafts wait. {@link #triHalf} gives a triangle's reach on its row; the centres are from the middle.
     */
    static final int TRI_H = PLAQUE_H, TRI_UP_AT = 27, TRI_DOWN_AT = 45, GEM_R = 5, GEM_AT = 22;

    /** A triangle's reach from its centre on row {@code j} (0 the top): flat, half again as wide as tall. */
    static int triHalf(int j, boolean up) { return 3 * (up ? j : TRI_H - 1 - j) / 2; }

    /** A vital feather: its inner end at the spine's top (it moves out with {@link #sweep}), and its length. */
    static final int INNER = 12, BAR_W = 80, OUTER = INNER + BAR_W;
    static final int BIG_H = 5, THIN_H = 2;
    /** The tall bar's and the thin line's tops, up from the bottom of the window. */
    static final int BIG_UP = 51, THIN_UP = 42;
    /** A feather's glyph socket: past its outer tip by {@link #SOCKET_GAP}, this wide and tall, centred on the bar. */
    static final int SOCKET_GAP = 1, SOCKET_W = 11, SOCKET_H = 7;
    /** A secondary feather: a short line, the rows stacked upward from {@link #ROWS_UP}. */
    static final int ROW_H = 8, ROW_W = 38, ROW_LINE = 2, ROWS_UP = 59;
    /** The sweep stops here, so a tall stack of secondary rows climbs straight instead of running off the window. */
    static final int SWEEP_CAP = 40;
    /** The off-hand slot and the attack indicator reach this far out from the hotbar's middle. */
    static final int HOTBAR_HALF = 91, HAND = 29, GAP = 4;
    static final int FIG_W = 16, FIG_H = 27, DROP_W = 6;
    /** Room for Iron's spell bar left of the figure. */
    static final int SPELLS_W = 74, MARGIN = 2;

    private CrownLayout() {}

    static int spineY(int guiH) { return guiH - SPINE_UP; }

    /** The spine's row {@code k} (0 the top) reaches this far from the middle: its ends lean out as they rise. */
    static int spineHalf(int k) { return SPINE_HALF - k; }

    /** The plaque's top, standing on the spine. */
    static int plaqueY(int guiH) { return spineY(guiH) - PLAQUE_H; }

    /** The plaque's row {@code j} (0 the top) reaches this far from the middle: pointed at both sides. */
    static int plaqueHalf(int j) { return PLAQUE_HALF - Math.abs(j - PLAQUE_H / 2); }

    /** Rows above the spine's top for screen row {@code y}. */
    static int u(int guiH, int y) { return spineY(guiH) - y; }

    /** How far the wing has swept out at {@code u} rows above the spine. */
    static int sweep(int u) { return Math.max(0, Math.min(u, SWEEP_CAP)); }

    static int bigY(int guiH) { return guiH - BIG_UP; }

    static int thinY(int guiH) { return guiH - THIN_UP; }

    /** The top of secondary row {@code i}, 0 nearest the vitals. */
    static int rowY(int guiH, int i) { return guiH - ROWS_UP - i * ROW_H; }

    /** A secondary row's line: its top, inside its row. */
    static int rowLineY(int guiH, int i) { return rowY(guiH, i) + (SOCKET_H - ROW_LINE) / 2; }

    /** A vital feather's outer tip, from the middle, on screen row {@code y}. */
    static int vitalOuter(int guiH, int y) { return OUTER + sweep(u(guiH, y)); }

    /** A secondary feather's outer tip: as a vital's, so the sockets climb in one slanted column. */
    static int rowOuter(int guiH, int y) { return vitalOuter(guiH, y); }

    /** A feather's socket centre row: the middle of its bar ({@code top}, {@code tall}). */
    static int socketMid(int top, int tall) { return top + tall / 2; }

    /** The socket's top. */
    static int socketY(int top, int tall) { return socketMid(top, tall) - SOCKET_H / 2; }

    /**
     * The left x and the end x (exclusive) of the pixels {@code from} to {@code to} out from the middle on one side;
     * the right half starts at the middle column, so the halves mirror about it.
     */
    static int[] span(int guiW, boolean left, int from, int to) {
        int cx = guiW / 2;
        return left ? new int[]{cx - to, cx - from} : new int[]{cx + from, cx + to};
    }

    /** The left x of a socket's glyph, centred on the socket at row {@code mid}. */
    static int glyphX(int guiW, boolean left, int outerAtMid) {
        int[] s = span(guiW, left, outerAtMid + SOCKET_GAP, outerAtMid + SOCKET_GAP + SOCKET_W);
        return s[0] + (SOCKET_W - HudGlyph.SIZE) / 2;
    }

    /** The limb figure's left x: outside the off-hand slot. */
    static int figureX(int guiW) { return guiW / 2 - HOTBAR_HALF - HAND - GAP - FIG_W; }

    /** The first worn badge's left x: outside the attack indicator. */
    static int badgesX(int guiW) { return guiW / 2 + HOTBAR_HALF + HAND + GAP; }

    /** Where the Ledger's quill stands: over the right wing's highest row ({@code rows} of them shown), near its tip. */
    static int[] quill(int guiW, int guiH, int rows) {
        int top = rows == 0 ? socketY(bigY(guiH), BIG_H) : rowY(guiH, rows - 1);
        return new int[]{guiW / 2 + rowOuter(guiH, top) - 12, top};
    }

    /**
     * Where another mod's piece may stand ({@code x, y, w}; its bottom on y): left of the figure, or over the left
     * wing's first row when the window is too narrow for that.
     */
    static int[] standing(int guiW, int guiH) {
        int x = figureX(guiW) - DROP_W - GAP - SPELLS_W;
        if (x >= MARGIN) return new int[]{x, guiH, SPELLS_W};
        int y = rowY(guiH, 1);
        return new int[]{guiW / 2 - rowOuter(guiH, y), y, BAR_W};
    }
}
