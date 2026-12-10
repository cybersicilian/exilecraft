package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The crown's angular pieces ({@link CrownLayout} places them): the slanted feathers of the wings with their glyph
 * sockets, and the level's spine and plaque across the hotbar. Every piece is drawn a row at a time, each row shifted
 * by the wing's sweep, so the edges are clean one-pixel steps.
 */
final class HudWing {
    /** How dark a feather's empty track is: its own colour, mostly shadow, so even an empty bar says which it is. */
    static final float TRACK = 0.72f;
    static final int SHADOW = DuskArt.argb(0x0A0705, 190);

    private HudWing() {}

    /** One feather to draw: where its bar stands, how long it is, and what it shows. */
    record Feather(int top, int tall, int length, float fraction, int colour) {}

    /** Fills from {@code from} to {@code to} out from the middle on row {@code y}, nudged {@code dx} outward. */
    static void row(GuiGraphics g, int w, boolean left, int y, int from, int to, int dx, int argb) {
        if (to <= from) return;
        int[] s = CrownLayout.span(w, left, from + dx, to + dx);
        g.fill(s[0], y, s[1], y + 1, argb);
    }

    /**
     * A feather: its slanted bar, filled from the outer tip inward by its fraction, ringed in {@code ring} (0: the
     * plain shadow) and shifted {@code dx} for a shudder.
     */
    static void feather(GuiGraphics g, int w, int h, boolean left, Feather f, int dx, int ring) {
        int edge = ring != 0 ? ring : SHADOW;
        for (int y = f.top() - 1; y <= f.top() + f.tall(); y++) {
            int o = CrownLayout.vitalOuter(h, y);
            row(g, w, left, y, o - f.length() - 1, o + 1, dx, edge);
        }
        int track = DuskArt.opaque(Bezel.mix(f.colour(), Dusk.EDGE, TRACK));
        int n = Math.round(f.length() * Mth.clamp(f.fraction(), 0f, 1f));
        for (int k = 0; k < f.tall(); k++) {
            int y = f.top() + k, o = CrownLayout.vitalOuter(h, y);
            row(g, w, left, y, o - f.length(), o, dx, track);
            int c = k == 0 ? DuskArt.shade(f.colour(), 1.28f, 14)
                    : k == f.tall() - 1 && f.tall() > 3 ? DuskArt.shade(f.colour(), 0.72f, 0) : DuskArt.opaque(f.colour());
            row(g, w, left, y, o - n, o, dx, c);
        }
    }

    /** A one-pixel mark across the feather, {@code at} of its length in from the tip (Second Nature's heading). */
    static void mark(GuiGraphics g, int w, int h, boolean left, Feather f, float at, int dx, int argb) {
        int n = Mth.clamp(Math.round(f.length() * at), 1, f.length());
        for (int y = f.top() - 1; y <= f.top() + f.tall(); y++) {
            int o = CrownLayout.vitalOuter(h, y);
            row(g, w, left, y, o - n, o - n + 1, dx, argb);
        }
    }

    /**
     * The socket past a feather's tip, holding its glyph: a rim in the feather's colour round a dark face, the glyph
     * upright in its middle. The socket names the bar, so it is drawn even when the bar has nothing to read.
     */
    static void socket(GuiGraphics g, int w, int h, boolean left, Feather f, HudGlyph glyph, int ink, int dx) {
        int top = CrownLayout.socketY(f.top(), f.tall()), mid = CrownLayout.socketMid(f.top(), f.tall());
        int rim = DuskArt.opaque(Bezel.mix(f.colour(), Dusk.EDGE, 0.35f));
        int face = DuskArt.opaque(Bezel.mix(f.colour(), Dusk.SLOT, 0.86f));
        for (int k = -1; k <= CrownLayout.SOCKET_H; k++) {
            int y = top + k, a = CrownLayout.vitalOuter(h, y) + CrownLayout.SOCKET_GAP, b = a + CrownLayout.SOCKET_W;
            row(g, w, left, y, a - 1, b + 1, dx, SHADOW);
            if (k < 0 || k == CrownLayout.SOCKET_H) continue;
            boolean border = k == 0 || k == CrownLayout.SOCKET_H - 1;
            row(g, w, left, y, a, b, dx, rim);
            if (!border) row(g, w, left, y, a + 1, b - 1, dx, face);
        }
        int gx = CrownLayout.glyphX(w, left, CrownLayout.vitalOuter(h, mid)) + (left ? -dx : dx);
        int gy = mid - HudGlyph.SIZE / 2;
        HudPlate.glyph(g, gx + 1, gy + 1, glyph, DuskArt.argb(Dusk.EDGE, 200));
        HudPlate.glyph(g, gx, gy, glyph, ink);
    }

    /** The level's spine across the hotbar: slanted ends, filled left to right with the way to the next level. */
    static void spine(GuiGraphics g, int w, int h, float fraction) {
        int cx = w / 2, y0 = CrownLayout.spineY(h);
        for (int k = -1; k <= CrownLayout.SPINE_H; k++) {
            int half = CrownLayout.spineHalf(Mth.clamp(k, 0, CrownLayout.SPINE_H - 1)) + 1;
            g.fill(cx - half, y0 + k, cx + half, y0 + k + 1, SHADOW);
        }
        int track = DuskArt.opaque(Bezel.mix(Dusk.GILT, Dusk.EDGE, TRACK));
        for (int k = 0; k < CrownLayout.SPINE_H; k++) {
            int half = CrownLayout.spineHalf(k), y = y0 + k;
            g.fill(cx - half, y, cx + half, y + 1, track);
            int n = Math.round(2 * half * Mth.clamp(fraction, 0f, 1f));
            if (n == 0) continue;
            g.fill(cx - half, y, cx - half + n, y + 1, k == 0 ? DuskArt.opaque(Dusk.GILT_HI) : DuskArt.opaque(Dusk.GILT));
            if (n < 2 * half) g.fill(cx - half + n - 1, y, cx - half + n, y + 1, DuskArt.opaque(0xFFF4D8));
        }
    }

    /**
     * The level plaque on the spine's middle, pointed at both sides: the character level in it, its rim bright and
     * its face red while a level-up draft waits ({@code face} is the caller's), nothing written before the server
     * has said ({@code level} 0).
     */
    static void plaque(GuiGraphics g, int w, int h, int level, int rim, int face, int ink) {
        int cx = w / 2, y0 = CrownLayout.plaqueY(h);
        for (int j = 0; j < CrownLayout.PLAQUE_H; j++) {
            int half = CrownLayout.plaqueHalf(j), y = y0 + j;
            g.fill(cx - half - 1, y, cx + half + 2, y + 1, DuskArt.opaque(Dusk.EDGE));
            if (j >= 1 && j < CrownLayout.PLAQUE_H - 1) g.fill(cx - half, y, cx + half + 1, y + 1, rim);
            if (j >= 2 && j < CrownLayout.PLAQUE_H - 2) g.fill(cx - half + 1, y, cx + half, y + 1, face);
        }
        if (level <= 0) return;
        Font font = Minecraft.getInstance().font;
        String n = Integer.toString(level);
        g.drawString(font, n, cx - (font.width(n) - 1) / 2, y0 + 2, ink, true);
    }

    /**
     * A feather's name beside its socket, on the outer side, on a dark tag (Ian, 2026-12-10: "I'm still not sure what
     * some of those bars are"). {@code alpha} fades it in and out; the left wing's names end at the socket.
     */
    static void label(GuiGraphics g, int w, int h, boolean left, Feather f, net.minecraft.network.chat.Component name, int alpha) {
        if (alpha <= 8) return;
        Font font = Minecraft.getInstance().font;
        int mid = CrownLayout.socketMid(f.top(), f.tall());
        int from = CrownLayout.vitalOuter(h, mid) + CrownLayout.SOCKET_GAP + CrownLayout.SOCKET_W + 3;
        int tw = font.width(name);
        int x = left ? Math.max(2, w / 2 - from - tw) : Math.min(w - 2 - tw, w / 2 + from), y = mid - 3;
        g.fill(x - 2, y - 1, x + tw + 1, y + 8, DuskArt.argb(Dusk.EDGE, Math.round(alpha * 0.7f)));
        g.drawString(font, name, x, y, DuskArt.argb(Bezel.mix(f.colour(), Dusk.TEXT, 0.55f), Math.max(alpha, 9)), true);
    }

    /**
     * A flat triangle on the spine beside the plaque, pointing {@code up} or down, centred {@code at} from the middle on
     * the right: a rim in {@code rim} round a dark face, {@code text} in small digits by its wide side.
     */
    static void triangle(GuiGraphics g, int w, int h, int at, boolean up, int rim, int face, String text, int ink) {
        int cx = w / 2 + at, y0 = CrownLayout.plaqueY(h), last = CrownLayout.TRI_H - 1;
        for (int j = 0; j < CrownLayout.TRI_H; j++) {
            int half = CrownLayout.triHalf(j, up), y = y0 + j, fromBase = up ? last - j : j;
            g.fill(cx - half - 1, y, cx + half + 2, y + 1, DuskArt.opaque(Dusk.EDGE));
            if (fromBase >= 1) g.fill(cx - half, y, cx + half + 1, y + 1, rim);
            if (fromBase >= 2 && half >= 1) g.fill(cx - half + 1, y, cx + half, y + 1, face);
        }
        tiny(g, text, cx, y0 + (up ? last - 6 : 2), ink);
    }

    /** The diamond on the spine left of the plaque, {@code text} in small digits in its middle. */
    static void gem(GuiGraphics g, int w, int h, int rim, int face, String text, int ink) {
        int cx = w / 2 - CrownLayout.GEM_AT - 1, cy = CrownLayout.plaqueY(h) + CrownLayout.PLAQUE_H / 2;
        DuskArt.diamond(g, cx, cy, CrownLayout.GEM_R + 1, DuskArt.opaque(Dusk.EDGE));
        DuskArt.diamond(g, cx, cy, CrownLayout.GEM_R, rim);
        DuskArt.diamond(g, cx, cy, CrownLayout.GEM_R - 1, face);
        tiny(g, text, cx, cy - 2, ink);
    }

    /** Digits 3 x 5 and a 1-wide point, for figures in the HUD's small shapes, where the game's font won't fit. */
    static final String[] DIGITS = {"####.##.##.####", ".#.##..#..#.###", "###..#####..###", "###..#.##..####",
            "#.##.####..#..#", "####..###..####", "####..####.####", "###..#..#.#..#.", "####.#####.####",
            "####.####..####"};

    /** {@code text} (digits and points) in {@link #DIGITS}, centred on {@code cx}, its top at {@code y}, shadowed. */
    static void tiny(GuiGraphics g, String text, int cx, int y, int ink) {
        int width = -1;
        for (char c : text.toCharArray()) width += (c == '.' ? 1 : 3) + 1;
        int x = cx - width / 2, shadow = DuskArt.argb(Dusk.EDGE, 200);
        for (char c : text.toCharArray()) {
            if (c == '.') {
                g.fill(x + 1, y + 5, x + 2, y + 6, shadow);
                g.fill(x, y + 4, x + 1, y + 5, ink);
                x += 2;
                continue;
            }
            if (c < '0' || c > '9') continue;
            String d = DIGITS[c - '0'];
            for (int k = 0; k < 15; k++) {
                if (d.charAt(k) != '#') continue;
                int px = x + k % 3, py = y + k / 3;
                g.fill(px + 1, py + 1, px + 2, py + 2, shadow);
            }
            for (int k = 0; k < 15; k++) {
                if (d.charAt(k) == '#') g.fill(x + k % 3, y + k / 3, x + k % 3 + 1, y + k / 3 + 1, ink);
            }
            x += 4;
        }
    }
}
