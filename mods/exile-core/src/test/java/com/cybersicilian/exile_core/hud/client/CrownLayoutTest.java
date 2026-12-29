package com.cybersicilian.exile_core.hud.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CrownLayoutTest {
    /** 1080p at GUI scales 3, 4 and 2, and the smallest window the game allows. */
    private static final int[][] WINDOWS = {{640, 360}, {480, 270}, {960, 540}, {320, 240}};
    /** The most secondary rows one wing shows at once (air, adrenaline, casting, continence, mount, jump). */
    private static final int MOST_ROWS = 6;
    private static final int H = 360;

    @Test
    void namesClearTheFrameQuillAndEachOtherEvenAtMinimumWidth() {
        for (int width : new int[]{320, 360, 399, 400, 480, 640}) {
            for (int rows = 0; rows <= MOST_ROWS; rows++) {
                int top = CrownLayout.blockTop(H, rows);
                var tags = CrownLayout.labels(width, H, rows);
                assertTrue(tags.width() >= 58);
                assertTrue(tags.offset() + tags.width() <= width / 2 - 2);
                assertTrue(tags.offset() >= 100, "clear the centre names");
                assertTrue(tags.y(0) + 9 < H - CrownLayout.FIG_H - 2);
                assertTrue(tags.offset() - 2 > CrownLayout.plateHalf(H, top) || tags.y(0) + 9 < top - 9);
                var names = tags.aboveReadout();
                assertTrue(names.y(0) + 9 < tags.y(0) - 1);
                assertTrue(names.y(CrownLayout.BAND_ROWS + rows - 1) >= 1);
                for (int i = 1; i < CrownLayout.BAND_ROWS + rows; i++) {
                    assertTrue(tags.y(i) + 9 < tags.y(i - 1) - 1);
                }
            }
        }
    }

    @Test
    void theWingsMirrorAboutTheMiddle() {
        for (int[] win : WINDOWS) {
            int mid = win[0] / 2;
            int[] l = CrownLayout.span(win[0], true, 10, 50), r = CrownLayout.span(win[0], false, 10, 50);
            assertEquals(mid - l[0], r[1] - mid);
            assertEquals(mid - l[1], r[0] - mid);
            int gl = CrownLayout.glyphX(win[0], true, 120), gr = CrownLayout.glyphX(win[0], false, 120);
            assertEquals(mid - gl, gr + HudGlyph.SIZE - mid);
        }
    }

    @Test
    void everySlantIsOnePixelPerRow() {
        for (int y = CrownLayout.bandY(H, 3); y < CrownLayout.spineY(H); y++) {
            assertEquals(CrownLayout.outer(H, y) + 1, CrownLayout.outer(H, y - 1));
        }
        for (int j = 1; j < CrownLayout.PIECE_H; j++) {
            assertEquals(1, Math.abs(CrownLayout.plaqueHalf(j) - CrownLayout.plaqueHalf(j - 1)));
            assertEquals(1, Math.abs(CrownLayout.gemHalf(j) - CrownLayout.gemHalf(j - 1)));
            assertEquals(1, CrownLayout.triHalf(j, true) - CrownLayout.triHalf(j - 1, true));
            assertEquals(-1, CrownLayout.triHalf(j, false) - CrownLayout.triHalf(j - 1, false));
        }
        assertEquals(CrownLayout.spineHalf(0), CrownLayout.spineHalf(1) + 1);
    }

    @Test
    void theCentrePiecesAreTwoBandsTallAndStandOnTheSpine() {
        assertEquals(CrownLayout.bandY(H, CrownLayout.BAND_BIG), CrownLayout.pieceY(H));
        assertEquals(CrownLayout.spineY(H), CrownLayout.bandY(H, CrownLayout.BAND_THIN) + CrownLayout.BAND_H);
        assertEquals(CrownLayout.spineY(H), CrownLayout.pieceY(H) + CrownLayout.PIECE_H);
        assertTrue(CrownLayout.spineY(H) + CrownLayout.SPINE_H < H - 22, "the spine stops short of the hotbar");
        for (int k = 0; k < CrownLayout.SPINE_H; k++) {   // border to border: the spine fills the plate's width
            int y = CrownLayout.spineY(H) + k;
            assertEquals(CrownLayout.plateHalf(H, y) - CrownLayout.PAD - CrownLayout.FRAME, CrownLayout.spineHalf(k));
        }
    }

    /** Pieces that meet run parallel with a one-pixel seam; where they don't, they never touch. */
    @Test
    void theSeamsAreFlush() {
        int flushHex = 0;
        for (int j = 0; j < CrownLayout.PIECE_H; j++) {
            int hexRight = CrownLayout.plaqueHalf(j), upLeft = CrownLayout.TRI_UP_AT - CrownLayout.triHalf(j, true);
            int upRight = CrownLayout.TRI_UP_AT + CrownLayout.triHalf(j, true);
            int downLeft = CrownLayout.TRI_DOWN_AT - CrownLayout.triHalf(j, false);
            int downRight = CrownLayout.TRI_DOWN_AT + CrownLayout.triHalf(j, false);
            int gemRight = -CrownLayout.GEM_AT + CrownLayout.gemHalf(j);
            assertTrue(upLeft - hexRight >= 2);
            if (upLeft - hexRight == 2) flushHex++;
            assertEquals(2, downLeft - upRight, "the triangles interlock");
            int u = CrownLayout.PIECE_H - j, wingInner = CrownLayout.OUTER - CrownLayout.BAR_W + CrownLayout.sweep(u);
            assertEquals(2, wingInner - downRight, "the right wing runs along the down triangle");
            assertTrue(-CrownLayout.plaqueHalf(j) - gemRight >= 2);
        }
        assertEquals(CrownLayout.PIECE_H - CrownLayout.MID_ROW, flushHex, "the hex's lower sides run along the up triangle");
    }

    @Test
    void theWingsFitTheWindowAndClearTheFigureAndBadges() {
        for (int[] win : WINDOWS) {
            int w = win[0], h = win[1], mid = w / 2;
            int reach = CrownLayout.outer(h, CrownLayout.rowY(h, MOST_ROWS - 1)) + 1;
            assertTrue(mid - reach >= 0 && mid + reach <= w, "the highest band fits");
            int figureTop = h - CrownLayout.FIG_H - 2, low = CrownLayout.outer(h, figureTop) + 1;
            assertTrue(mid - low > CrownLayout.figureX(w) + CrownLayout.FIG_W);
            assertTrue(mid + low < CrownLayout.badgesX(w));
        }
    }

    @Test
    void anotherPieceStandsLeftOfTheFigureOrOnTheWingInANarrowWindow() {
        int[] wide = CrownLayout.standing(640, 360);
        assertTrue(wide[0] + wide[2] < CrownLayout.figureX(640));
        assertEquals(360, wide[1]);
        int[] narrow = CrownLayout.standing(320, 240);
        assertTrue(narrow[0] >= 0);
        assertTrue(narrow[1] < CrownLayout.bandY(240, CrownLayout.BAND_BIG));
    }
}
