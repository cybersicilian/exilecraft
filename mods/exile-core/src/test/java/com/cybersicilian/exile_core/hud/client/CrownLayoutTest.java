package com.cybersicilian.exile_core.hud.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CrownLayoutTest {
    /** 1080p at GUI scales 3, 4 and 2, and the smallest window the game allows. */
    private static final int[][] WINDOWS = {{640, 360}, {480, 270}, {960, 540}, {320, 240}};

    @Test
    void theHalvesMirrorAndFitTheHotbar() {
        for (int[] win : WINDOWS) {
            int mid = win[0] / 2, left = CrownLayout.barX(win[0], true), right = CrownLayout.barX(win[0], false);
            assertEquals(mid - left, right + CrownLayout.BAR_W - mid);
            assertTrue(mid - left <= CrownLayout.HOTBAR_HALF);
            assertTrue(left + CrownLayout.BAR_W < right);
        }
    }

    @Test
    void theBarsStandClearOfTheHotbarAndEachOther() {
        for (int[] win : WINDOWS) {
            int h = win[1];
            assertTrue(CrownLayout.bigY(h) + CrownLayout.BIG_H < CrownLayout.thinY(h));
            assertTrue(CrownLayout.thinY(h) + CrownLayout.THIN_H < h - 22);
            assertTrue(CrownLayout.rowY(h, 0) + HudGlyph.SIZE < CrownLayout.bigY(h));
        }
    }

    @Test
    void eachVitalsGlyphStandsClearOfItsBarTheOtherGlyphAndTheHotbar() {
        for (int[] win : WINDOWS) {
            int w = win[0], h = win[1], mid = w / 2;
            int left = CrownLayout.vitalX(w, true), right = CrownLayout.vitalX(w, false);
            assertEquals(mid - left, right + CrownLayout.VITAL_W - mid);
            // A bar's frame reaches a pixel past it; a glyph's shadow a pixel right and down.
            assertTrue(CrownLayout.rowGlyphX(w, true) + HudGlyph.SIZE + 1 <= left - 1);
            assertTrue(right + CrownLayout.VITAL_W + 1 < CrownLayout.rowGlyphX(w, false));
            int big = CrownLayout.vitalGlyphY(h, true), thin = CrownLayout.vitalGlyphY(h, false);
            assertTrue(big + HudGlyph.SIZE + 1 <= thin);
            assertTrue(thin + HudGlyph.SIZE <= h - 22);
            assertTrue(CrownLayout.rowY(h, 0) + HudGlyph.SIZE + 1 < big);
        }
    }

    @Test
    void secondaryRowsKeepClearOfEachOther() {
        for (int[] win : WINDOWS) {
            assertTrue(CrownLayout.rowLineX(win[0], true) + CrownLayout.ROW_W < CrownLayout.rowLineX(win[0], false));
            assertTrue(CrownLayout.rowLineX(win[0], false) + CrownLayout.ROW_W < CrownLayout.rowGlyphX(win[0], false));
        }
    }

    @Test
    void anotherPieceStandsLeftOfTheFigureOrOnTheCrownInANarrowWindow() {
        int[] wide = CrownLayout.standing(640, 360);
        assertTrue(wide[0] + wide[2] < CrownLayout.figureX(640));
        assertEquals(360, wide[1]);
        int[] narrow = CrownLayout.standing(320, 240);
        assertEquals(CrownLayout.barX(320, true), narrow[0]);
        assertTrue(narrow[1] < CrownLayout.bigY(240));
    }
}
