package com.cybersicilian.exile_core.hud.client;

/**
 * Where the HUD's two wings go ({@link HudPlate}), free of Minecraft types so plain JUnit covers it. The wings flank
 * the hotbar, level with it, leaving room on each side for vanilla's off-hand slot and the hotbar attack indicator, so
 * the eye stays low and centred. Their bars stretch with the room there is, between {@link #MIN_BAR} and
 * {@link #MAX_BAR}; a window too narrow for that stacks the wings just above the hotbar, split at its middle.
 */
final class HudWingLayout {
    /** Half the hotbar (91) plus the off-hand slot or attack indicator beside it (29). */
    static final int HOTBAR_CLEAR = 120;
    static final int HOTBAR_H = 22, GAP = 2, MARGIN = 2;
    static final int MIN_BAR = 24, MAX_BAR = 56;

    /**
     * Where the wings sit: the left wing's right edge, the right wing's left edge, the wings' common bottom, how wide
     * each bar is, and whether the wings had to stand above the hotbar.
     */
    record Placement(int leftEdge, int rightEdge, int bottom, int barW, boolean above) {}

    private HudWingLayout() {}

    /**
     * Places the wings on a {@code guiW} x {@code guiH} screen. {@code leftFixed} and {@code rightFixed} are each
     * wing's whole width without its bar (bezel, padding, figure, glyph, worn strip).
     */
    static Placement place(int guiW, int guiH, int leftFixed, int rightFixed) {
        int centre = guiW / 2;
        int fixed = Math.max(leftFixed, rightFixed);
        int beside = centre - HOTBAR_CLEAR - GAP - MARGIN - fixed;
        if (beside >= MIN_BAR) {
            return new Placement(centre - HOTBAR_CLEAR - GAP, centre + HOTBAR_CLEAR + GAP, guiH - MARGIN,
                    Math.min(MAX_BAR, beside), false);
        }
        int above = centre - 1 - MARGIN - fixed;
        return new Placement(centre - 1, centre + 1, guiH - HOTBAR_H - GAP,
                Math.max(MIN_BAR, Math.min(MAX_BAR, above)), true);
    }

    /** Height of {@code n} rows {@code rowH} tall with {@code gap} between them; 0 for none. */
    static int stack(int n, int rowH, int gap) {
        return n <= 0 ? 0 : n * (rowH + gap) - gap;
    }
}
