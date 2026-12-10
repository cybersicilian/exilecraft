package com.cybersicilian.exile_core.hud.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CrownLayoutTest {
    /** 1080p at GUI scales 3, 4 and 2, and the smallest window the game allows. */
    private static final int[][] WINDOWS = {{640, 360}, {480, 270}, {960, 540}, {320, 240}};
    /** The most secondary rows one wing shows at once (air, adrenaline, casting, continence, mount, jump). */
    private static final int MOST_ROWS = 6;

    @Test
    void theWingsMirrorAboutTheMiddle() {
        for (int[] win : WINDOWS) {
            int mid = win[0] / 2;
            int[] l = CrownLayout.span(win[0], true, 10, 50), r = CrownLayout.span(win[0], false, 10, 50);
            assertEquals(mid - l[0], r[1] - mid);
            assertEquals(mid - l[1], r[0] - mid);
            int gl = CrownLayout.glyphX(win[0], true, 92), gr = CrownLayout.glyphX(win[0], false, 92);
            assertEquals(mid - gl, gr + HudGlyph.SIZE - mid);
        }
    }

    @Test
    void featherRowsLeanOutwardAsTheyRise() {
        int h = 360;
        for (int y = CrownLayout.bigY(h); y < CrownLayout.thinY(h) + CrownLayout.THIN_H; y++) {
            assertEquals(CrownLayout.vitalOuter(h, y) + 1, CrownLayout.vitalOuter(h, y - 1));
        }
        assertEquals(CrownLayout.vitalOuter(h, CrownLayout.rowY(h, 50)), CrownLayout.OUTER + CrownLayout.SWEEP_CAP);
    }

    @Test
    void theSpineAndThePlaqueStandOnTheHotbar() {
        for (int[] win : WINDOWS) {
            int h = win[1];
            assertTrue(CrownLayout.spineY(h) + CrownLayout.SPINE_H < h - 22, "the spine stops short of the hotbar");
            assertTrue(CrownLayout.spineHalf(0) <= CrownLayout.HOTBAR_HALF);
            assertEquals(CrownLayout.spineY(h), CrownLayout.plaqueY(h) + CrownLayout.PLAQUE_H);
            assertEquals(CrownLayout.PLAQUE_HALF, CrownLayout.plaqueHalf(CrownLayout.PLAQUE_H / 2));
            assertTrue(CrownLayout.plaqueHalf(0) < CrownLayout.PLAQUE_HALF, "pointed at the sides");
        }
    }

    @Test
    void theFeathersClearThePlaque() {
        int h = 360;
        for (int[] bar : new int[][]{{CrownLayout.bigY(h), CrownLayout.BIG_H}, {CrownLayout.thinY(h), CrownLayout.THIN_H}}) {
            for (int y = bar[0] - 1; y <= bar[0] + bar[1]; y++) {
                int j = y - CrownLayout.plaqueY(h);
                if (j < 0 || j >= CrownLayout.PLAQUE_H) continue;
                assertTrue(CrownLayout.vitalOuter(h, y) - CrownLayout.BAR_W - 1 > CrownLayout.plaqueHalf(j) + 1);
            }
        }
    }

    @Test
    void theTrianglesAndTheDiamondClearThePlaqueAndTheWings() {
        int h = 360;
        assertTrue(CrownLayout.u(h, CrownLayout.thinY(h) + CrownLayout.THIN_H) > CrownLayout.u(h, CrownLayout.plaqueY(h)),
                "the lowest feather's shadow stands above the spine's pieces");
        for (int j = 0; j < CrownLayout.PLAQUE_H; j++) {
            int plaque = CrownLayout.plaqueHalf(j) + 1;
            assertTrue(CrownLayout.TRI_UP_AT - CrownLayout.triHalf(j, true) - 1 > plaque);
            assertTrue(CrownLayout.TRI_DOWN_AT - CrownLayout.triHalf(j, false) - 1
                    > CrownLayout.TRI_UP_AT + CrownLayout.triHalf(j, true) + 1);
        }
        assertTrue(CrownLayout.GEM_AT + 1 - CrownLayout.GEM_R - 1 > CrownLayout.PLAQUE_HALF + 1);
    }

        @Test
    void theSocketsStackWithoutOverlapping() {
        for (int[] win : WINDOWS) {
            int h = win[1];
            int big = CrownLayout.socketY(CrownLayout.bigY(h), CrownLayout.BIG_H);
            int thin = CrownLayout.socketY(CrownLayout.thinY(h), CrownLayout.THIN_H);
            assertTrue(big + CrownLayout.SOCKET_H <= thin);
            assertTrue(thin + CrownLayout.SOCKET_H <= CrownLayout.spineY(h));
            int row0 = CrownLayout.socketY(CrownLayout.rowLineY(h, 0), CrownLayout.ROW_LINE);
            assertTrue(row0 + CrownLayout.SOCKET_H <= big);
            int row1 = CrownLayout.socketY(CrownLayout.rowLineY(h, 1), CrownLayout.ROW_LINE);
            assertTrue(row1 + CrownLayout.SOCKET_H <= row0);
        }
    }

    @Test
    void theWingsFitTheWindowAndClearTheFigureAndBadges() {
        for (int[] win : WINDOWS) {
            int w = win[0], h = win[1], mid = w / 2;
            int top = CrownLayout.rowY(h, MOST_ROWS - 1);
            int reach = CrownLayout.rowOuter(h, top) + CrownLayout.SOCKET_GAP + CrownLayout.SOCKET_W + 1;
            assertTrue(mid - reach >= 0, "the left wing's highest socket fits");
            assertTrue(mid + reach <= w, "the right wing's highest socket fits");
            // Below the figure's top the wing stops short of the off-hand slot's far edge, and of the badges.
            int lowest = CrownLayout.socketY(CrownLayout.thinY(h), CrownLayout.THIN_H);
            int low = CrownLayout.vitalOuter(h, lowest + CrownLayout.SOCKET_H - 1)
                    + CrownLayout.SOCKET_GAP + CrownLayout.SOCKET_W + 1;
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
        assertTrue(narrow[1] < CrownLayout.bigY(240));
    }
}
