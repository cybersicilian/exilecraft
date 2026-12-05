package com.cybersicilian.exile_core.ui.client.dusk;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class DuskInkTest {
    private static final int W = 256, H = 256, PW = 176, PH = 166, SLOT_X = 7, SLOT_Y = 83;
    private static final int RED = 0xFFCC2211;

    /** A vanilla-style screen: a bevelled grey panel with a row of wells, and one red mark of its own art. */
    private static int[] screen() {
        int[] px = new int[W * H];
        rect(px, 0, 0, PW, PH, 0xFF000000);
        rect(px, 1, 1, PW - 2, PH - 2, 0xFFFFFFFF);
        rect(px, 3, 3, PW - 4, PH - 4, 0xFF555555);
        rect(px, 3, 3, PW - 6, PH - 6, 0xFFC6C6C6);
        for (int i = 0; i < 9; i++) {
            int x = SLOT_X + i * 18;
            rect(px, x, SLOT_Y, 18, 18, 0xFFFFFFFF);
            rect(px, x, SLOT_Y, 17, 17, 0xFF373737);
            rect(px, x + 1, SLOT_Y + 1, 16, 16, 0xFF8B8B8B);
        }
        rect(px, 60, 30, 4, 4, RED);
        return px;
    }

    private static void rect(int[] px, int x, int y, int w, int h, int argb) {
        for (int r = y; r < y + h; r++) Arrays.fill(px, r * W + x, r * W + x + w, argb);
    }

    private static int at(int[] px, int x, int y) { return px[y * W + x] & 0xFFFFFF; }

    @Test
    void knowsAVanillaScreenFromAPicture() {
        assertTrue(DuskInk.isGrey(screen(), W, H, false));
        int[] picture = new int[W * H];
        Arrays.fill(picture, RED);
        assertFalse(DuskInk.isGrey(picture, W, H, false));
        assertFalse(DuskInk.isGrey(new int[1024 * 4], 1024, 4, false), "a large texture is a picture");
    }

    @Test
    void panelGoesDarkWithAGoldLine() {
        int[] out = DuskInk.ink(screen(), W, H, false);
        assertEquals(Dusk.PANEL, at(out, 100, 40));
        assertEquals(Dusk.EDGE, at(out, 88, 0));
        assertTrue(Arrays.stream(out).anyMatch(p -> (p & 0xFFFFFF) == Dusk.LINE), "the hairline");
    }

    @Test
    void wellsBecomeSlots() {
        int[] out = DuskInk.ink(screen(), W, H, false);
        for (int i = 0; i < 9; i++) assertEquals(Dusk.SLOT, at(out, SLOT_X + i * 18 + 8, SLOT_Y + 8), "slot " + i);
        assertEquals(Dusk.SLOT_EDGE, at(out, SLOT_X + 4, SLOT_Y));
    }

    @Test
    void colouredArtAndClearPixelsStay() {
        int[] in = screen(), out = DuskInk.ink(in, W, H, false);
        for (int i = 0; i < in.length; i++) if (in[i] == RED || in[i] == 0) assertEquals(in[i], out[i]);
        assertArrayEquals(screen(), in, "the input is left alone");
    }
}
