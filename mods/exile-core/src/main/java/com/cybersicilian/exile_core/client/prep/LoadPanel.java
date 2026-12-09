package com.cybersicilian.exile_core.client.prep;

import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The look the loading screens share, so making a world, receiving its terrain and crossing between dimensions read
 * as one panel ({@link PrepPanel}, {@link TerrainPanel}): a shaded box with a brass rim over whatever background the
 * screen keeps, the title in large paper type, brass bars over dark ground, and the lines under them in dim and faint
 * ink.
 */
final class LoadPanel {
    static final int PAPER = 0xFFEDE3CF;
    static final int DIM = 0xFF9C9180;
    static final int FAINT = 0xFF746B5E;
    static final int BRASS = 0xFFD9B26A;
    static final int RIM = 0xFF8A7350;
    static final int GROUND = 0xFF1E1A14;
    static final int SHADE = 0xB0100D0A;
    static final int PAD = 10;
    static final int BIG = 14;
    static final int THIN = 5;
    private static final float TITLE_SCALE = 1.5f;
    private static final int MAX_WIDTH = 360;

    private LoadPanel() {
    }

    /** The panel's inner width on a screen this wide. */
    static int width(int screenWidth) {
        return Math.min(MAX_WIDTH, screenWidth - 32);
    }

    /** The panel's top: a little above centre, so the eye meets the title first. */
    static int top(int screenHeight, int panelHeight) {
        return Math.max(4, (screenHeight - panelHeight) / 2 - 12);
    }

    /** The title's scale: large, shrunk to fit the width. */
    static float titleScale(Font font, Component title, int w) {
        return Math.min(TITLE_SCALE, w / (float) Math.max(1, font.width(title)));
    }

    static int titleHeight(float scale) {
        return Math.round(9 * scale);
    }

    /** The shaded box and its rim around content {@code w} wide at {@code x}, from {@code y} down {@code h}. */
    static void frame(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - PAD, y, x + w + PAD, y + h, SHADE);
        outline(g, x - PAD, y, w + 2 * PAD, h, RIM);
    }

    static void title(GuiGraphics g, Font font, Component title, int x, int y, int w, float scale) {
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, title, -font.width(title) / 2, 0, PAPER, true);
        g.pose().popPose();
    }

    /**
     * The bar: brass over dark ground; a light sweeps the fill so the bar reads as alive while uncounted work runs.
     * Returns the fill's width in pixels.
     */
    static int bar(GuiGraphics g, int x, int y, int w, int h, double fraction, boolean sweep) {
        ground(g, x, y, w, h);
        int fill = (int) Math.round((w - 2) * Math.max(0, Math.min(1, fraction)));
        if (fill > 0) {
            g.fill(x + 1, y + 1, x + 1 + fill, y + h - 1, BRASS);
            g.fill(x + 1, y + 1, x + 1 + fill, y + 2, 0x40FFFFFF);
        }
        if (sweep) {
            band(g, x, y, w, h, 16, 8, 0x30FFFFFF);
        }
        return fill;
    }

    /** The bar for work with no count: a brass shuttle crossing the dark ground, left to right, again and again. */
    static void shuttle(GuiGraphics g, int x, int y, int w, int h) {
        ground(g, x, y, w, h);
        int[] span = band(g, x, y, w, h, Math.max(16, (w - 2) / 5), 4, BRASS);
        if (span[1] > span[0]) {
            g.fill(span[0], y + 1, span[1], y + 2, 0x40FFFFFF);
        }
    }

    static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    /** "1:23": a wait so far. */
    static String clock(long millis) {
        long s = Math.max(0, millis) / 1000;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    private static void ground(GuiGraphics g, int x, int y, int w, int h) {
        outline(g, x, y, w, h, RIM);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, GROUND);
    }

    /** A band {@code wide} pixels moving one pixel every {@code msPerPixel}, clipped to the bar; returns its span. */
    private static int[] band(GuiGraphics g, int x, int y, int w, int h, int wide, int msPerPixel, int color) {
        int span = Math.max(1, w - 2 + wide);
        int at = (int) (Util.getMillis() / msPerPixel % span) - wide;
        int a = Math.max(x + 1, x + 1 + at);
        int b = Math.min(x + w - 1, x + 1 + at + wide);
        if (b > a) {
            g.fill(a, y + 1, b, y + h - 1, color);
        }
        return new int[] {a, b};
    }
}
