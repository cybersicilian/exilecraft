package com.cybersicilian.exile_core.ui.client.dusk;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The dusk look drawn in code, for what has no texture: panels, slots, bars, diamonds and spaced headings. Colours are
 * {@link Dusk}'s RGB; {@code alpha} is 0 to 255.
 */
public final class DuskArt {
    private DuskArt() {}

    /** Launcher option read once at class initialization. Off preserves the original one-pixel fills. */
    public static final boolean BATCH_HUD = Boolean.parseBoolean(System.getProperty("exilecraft.optimize.hud", "true"));

    /** Draw contiguous runs in a row, low bit at the left. No change to colour, row order or blending. */
    public static void inkRow(GuiGraphics g, int x, int y, int mask, int argb) {
        while (mask != 0) {
            int first = Integer.numberOfTrailingZeros(mask);
            if (!BATCH_HUD) {
                g.fill(x + first, y, x + first + 1, y + 1, argb);
                mask &= mask - 1;
                continue;
            }
            int end = first + Integer.numberOfTrailingZeros(~(mask >>> first));
            g.fill(x + first, y, x + end, y + 1, argb);
            // Add one to the lowest run and clear it, including runs reaching the sign bit.
            mask &= mask + Integer.lowestOneBit(mask);
        }
    }

    /** Draw the low width bits of each of the first height rows of a monochrome bitmap. */
    public static void bitmap(GuiGraphics g, int x, int y, int[] rows, int width, int height, int argb) {
        if (width <= 0) return;
        int clip = width >= Integer.SIZE ? -1 : (1 << width) - 1;
        for (int j = 0; j < height; j++) inkRow(g, x, y + j, rows[j] & clip, argb);
    }

    public static int argb(int rgb, int alpha) { return Mth.clamp(alpha, 0, 255) << 24 | rgb & 0xFFFFFF; }

    public static int opaque(int rgb) { return 0xFF000000 | rgb; }

    /** A dark panel with one gilt hairline and a small diamond at each corner. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, int alpha) {
        int edge = argb(Dusk.EDGE, alpha), line = opaque(Dusk.LINE);
        g.fill(x + 1, y, x + w - 1, y + h, edge);
        g.fill(x, y + 1, x + 1, y + h - 1, edge);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, edge);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, argb(Dusk.PANEL, alpha));
        g.fill(x + 6, y + 3, x + w - 6, y + 4, line);
        g.fill(x + 6, y + h - 4, x + w - 6, y + h - 3, line);
        g.fill(x + 3, y + 6, x + 4, y + h - 6, line);
        g.fill(x + w - 4, y + 6, x + w - 3, y + h - 6, line);
        diamond(g, x + 4, y + 4, 1, opaque(Dusk.GILT));
        diamond(g, x + w - 5, y + 4, 1, opaque(Dusk.GILT));
        diamond(g, x + 4, y + h - 5, 1, opaque(Dusk.GILT));
        diamond(g, x + w - 5, y + h - 5, 1, opaque(Dusk.GILT));
    }

    public static void slot(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, opaque(Dusk.SLOT_EDGE));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, opaque(Dusk.SLOT));
    }

    /** A one-pixel outline just inside x, y, w, h. */
    public static void box(GuiGraphics g, int x, int y, int w, int h, int argb) {
        g.fill(x, y, x + w, y + 1, argb);
        g.fill(x, y + h - 1, x + w, y + h, argb);
        g.fill(x, y + 1, x + 1, y + h - 1, argb);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
    }

    /** A filled diamond reaching {@code r} pixels from its centre. */
    public static void diamond(GuiGraphics g, int cx, int cy, int r, int argb) {
        for (int d = -r; d <= r; d++) {
            int half = r - Math.abs(d);
            g.fill(cx - half, cy + d, cx + half + 1, cy + d + 1, argb);
        }
    }

    /** A gilt line with a small diamond in the middle. */
    public static void rule(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 1, opaque(Dusk.LINE));
        diamond(g, x + w / 2, y, 1, opaque(Dusk.GILT));
    }

    /** A bar on its dark backing (one pixel out on each side), filled from the left, or from the right when mirrored. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float fraction, int rgb, boolean mirrored) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, argb(0x0A0705, 190));
        barFill(g, x, y, w, h, fraction, rgb, mirrored);
    }

    /** A bar's fill alone, lit along its top and shaded along its bottom, for drawing one fill over another. */
    public static void barFill(GuiGraphics g, int x, int y, int w, int h, float fraction, int rgb, boolean mirrored) {
        int n = Math.round(w * Mth.clamp(fraction, 0f, 1f));
        if (n == 0) return;
        int bx = mirrored ? x + w - n : x;
        g.fill(bx, y, bx + n, y + h, opaque(rgb));
        g.fill(bx, y, bx + n, y + 1, shade(rgb, 1.28f, 14));
        if (h > 3) g.fill(bx, y + h - 1, bx + n, y + h, shade(rgb, 0.72f, 0));
    }

    /** The colour scaled and lifted, opaque. */
    public static int shade(int rgb, float times, int plus) {
        int r = Math.min(255, Math.round((rgb >> 16 & 255) * times) + plus);
        int gr = Math.min(255, Math.round((rgb >> 8 & 255) * times) + plus);
        int b = Math.min(255, Math.round((rgb & 255) * times) + plus);
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    /** A heading with its letters set {@code gap} pixels apart, centred on {@code cx}; returns its width. */
    public static int spaced(GuiGraphics g, Font font, Component text, int cx, int y, int argb, int gap) {
        String s = text.getString();
        int[] points = s.codePoints().toArray();
        int w = -gap;
        for (int p : points) w += font.width(Character.toString(p)) + gap;
        int x = cx - w / 2;
        for (int p : points) {
            String letter = Character.toString(p);
            g.drawString(font, letter, x, y, argb, true);
            x += font.width(letter) + gap;
        }
        return w;
    }
}
