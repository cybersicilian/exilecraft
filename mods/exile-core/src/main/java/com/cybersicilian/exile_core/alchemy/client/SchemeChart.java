package com.cybersicilian.exile_core.alchemy.client;

import net.minecraft.client.gui.GuiGraphics;

/**
 * The scheme's layout and its pen. The sheet itself is drawn art ({@link SchemeSheet}); the marks on it (paths, rings,
 * ghosts) are drawn each frame in whole GUI pixels with the pen below, inside {@link GuiGraphics#drawManaged} so a
 * frame's fills go out together.
 */
final class SchemeChart {
    static final int INK = 0xFF3B2414, INK_FAINT = 0x803B2414, PAPER = 0xFFEADCB8;
    static final int CURDLE = 0xFF8A2A1A, EMBER = 0xFFE07020, EMBER_DARK = 0xFF7A220C, GLINT = 0xFFFFD77E;
    /** Paper between the rim and the sheet's edge, room for the deckle and the double rim. */
    static final int PAD = 11;

    private SchemeChart() {}

    /** Map units to GUI pixels about the rim's centre; map north is up. */
    record Plot(int cx, int cy, float k) {
        int x(float mapX) { return cx + Math.round(mapX * k); }
        int y(float mapY) { return cy - Math.round(mapY * k); }
    }

    static int size(int radius) { return 2 * (radius + PAD); }

    /** {@code over} laid on {@code under} at {@code alpha} of 255, opaque. */
    static int mix(int under, int over, int alpha) {
        float a = alpha / 255f;
        int r = Math.round(((under >> 16) & 0xFF) * (1 - a) + ((over >> 16) & 0xFF) * a);
        int g = Math.round(((under >> 8) & 0xFF) * (1 - a) + ((over >> 8) & 0xFF) * a);
        int b = Math.round((under & 0xFF) * (1 - a) + (over & 0xFF) * a);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    // --- the pen: whole pixels, each a fill ---------------------------------------------------------------------

    interface Pixel { void at(int x, int y); }

    /** Colour per pixel, for a line that turns red where it crosses a curdle. */
    interface Ink { int at(int x, int y); }

    static void dot(GuiGraphics g, int x, int y, int argb) { g.fill(x, y, x + 1, y + 1, argb); }

    /** A whole-pixel ring (midpoint), each pixel once; {@code dash} > 1 leaves gaps that long. */
    static void circle(int r, Pixel p, int dash) {
        if (r <= 0) {
            p.at(0, 0);
            return;
        }
        int x = r, y = 0, err = 1 - r, step = 0;
        while (x >= y) {
            if (dash <= 1 || (step / dash) % 2 == 0) {
                p.at(x, y);
                p.at(-x, -y);
                if (x != y) {
                    p.at(y, x);
                    p.at(-y, -x);
                }
                if (y != 0) {
                    p.at(-x, y);
                    p.at(x, -y);
                    if (x != y) {
                        p.at(y, -x);
                        p.at(-y, x);
                    }
                }
            }
            step++;
            y++;
            if (err < 0) err += 2 * y + 1;
            else {
                x--;
                err += 2 * (y - x) + 1;
            }
        }
    }

    static void ring(GuiGraphics g, int cx, int cy, int r, int argb, int dash) {
        circle(r, (dx, dy) -> dot(g, cx + dx, cy + dy, argb), dash);
    }

    /** A Bresenham line from a to b; {@code dash} > 1 draws that many pixels, then skips as many. */
    static void line(GuiGraphics g, int ax, int ay, int bx, int by, Ink ink, int dash) {
        int dx = Math.abs(bx - ax), dy = -Math.abs(by - ay), sx = ax < bx ? 1 : -1, sy = ay < by ? 1 : -1, err = dx + dy;
        for (int i = 0; ; i++) {
            if (dash <= 1 || (i / dash) % 2 == 0) dot(g, ax, ay, ink.at(ax, ay));
            if (ax == bx && ay == by) return;
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                ax += sx;
            }
            if (e2 <= dx) {
                err += dx;
                ay += sy;
            }
        }
    }

    /** A small hollow ring: where a ghost or a stroke would leave the brew. */
    static void endRing(GuiGraphics g, int x, int y, int argb) {
        ring(g, x, y, 2, argb, 1);
    }
}
