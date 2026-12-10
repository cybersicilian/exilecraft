package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The scheme's layout and its pen. The sheet itself is drawn art ({@link SchemeSheet}); the marks on it (paths, rings,
 * ghosts) are drawn each frame in whole GUI pixels with the pen below, inside {@link GuiGraphics#drawManaged} so a
 * frame's fills go out together. The drawn marks the sheet carries (curdle blots, pins, the path's cross) are here too, so
 * the cauldron's scheme and the Ledger's brew charts ({@code recipes/page/AlchemyPages}) draw one map one way (#2108).
 */
public final class SchemeChart {
    public static final int INK = 0xFF3B2414, INK_FAINT = 0x803B2414, PAPER = 0xFFEADCB8;
    static final int CURDLE = 0xFF8A2A1A, EMBER = 0xFFE07020, EMBER_DARK = 0xFF7A220C, GLINT = 0xFFFFD77E;
    /** Paper between the rim and the sheet's edge, room for the deckle and the double rim. */
    static final int PAD = 11;

    private SchemeChart() {}

    /** Map units to GUI pixels about the rim's centre; map north is up. */
    public record Plot(int cx, int cy, float k) {
        public int x(float mapX) { return cx + Math.round(mapX * k); }
        public int y(float mapY) { return cy - Math.round(mapY * k); }
    }

    /** The sheet's side for a rim of {@code radius}. */
    public static int size(int radius) { return 2 * (radius + PAD); }

    /** The rim's radius on a sheet {@code size} across ({@link #size}'s inverse). */
    public static int radiusFor(int size) { return size / 2 - PAD; }

    // --- the drawn marks, from tools/gui/alchemy_scheme/, always at their own size --------------------------------

    private static final String ART = "textures/alchemy/scheme/";
    /** A brass pin: an effect is there, not which. */
    public static final ResourceLocation PIN = art("pin");
    /** Where a queued or recorded path ends. */
    public static final ResourceLocation CROSS = art("cross");
    public static final int PIN_SIZE = 4, CROSS_SIZE = 7;
    /** Curdle blots are drawn at these sizes; each curdle takes the nearest to its true one. */
    private static final int[] BLOTS = {6, 8, 10, 12, 14, 16, 20, 24, 28, 32};
    private static final ResourceLocation[] BLOT = new ResourceLocation[BLOTS.length];
    static {
        for (int i = 0; i < BLOTS.length; i++) BLOT[i] = art("curdle_" + BLOTS[i]);
    }

    private static ResourceLocation art(String name) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, ART + name + ".png");
    }

    /** A drawn mark {@code size} pixels square, centred on x, y. */
    public static void mark(GuiGraphics g, ResourceLocation tex, int x, int y, int size) {
        g.blit(tex, x - size / 2, y - size / 2, 0f, 0f, size, size, size, size);
    }

    /** A curdle blot about {@code across} pixels wide (the drawn size nearest it), centred on x, y. */
    public static void blot(GuiGraphics g, int x, int y, int across) {
        int b = 0;
        for (int j = 1; j < BLOTS.length; j++) if (Math.abs(BLOTS[j] - across) < Math.abs(BLOTS[b] - across)) b = j;
        mark(g, BLOT[b], x, y, BLOTS[b]);
    }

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
    public interface Ink { int at(int x, int y); }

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

    public static void ring(GuiGraphics g, int cx, int cy, int r, int argb, int dash) {
        circle(r, (dx, dy) -> dot(g, cx + dx, cy + dy, argb), dash);
    }

    /** A Bresenham line from a to b; {@code dash} > 1 draws that many pixels, then skips as many. */
    public static void line(GuiGraphics g, int ax, int ay, int bx, int by, Ink ink, int dash) {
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
