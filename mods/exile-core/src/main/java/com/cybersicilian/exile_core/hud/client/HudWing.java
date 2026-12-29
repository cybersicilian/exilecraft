package com.cybersicilian.exile_core.hud.client;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The crown's pieces on {@link CrownLayout}'s grid: the wings' bands with their glyph cells, the level's spine, and the
 * hex, triangles and diamond on it. Each is drawn a row at a time on one 45-degree slant, over a faint shadow one
 * pixel wider, with a one-pixel rim and no hard outline (Ian, 2026-12-10: "flush, geometric, and sleek").
 */
final class HudWing {
    /** How dark a band's empty track is: its own colour, mostly shadow, so even an empty bar says which it is. */
    static final float TRACK = 0.72f;
    static final int SHADOW = DuskArt.argb(0x0A0705, 150);

    private HudWing() {}

    /** One band: its top row, its length to the tip, how full it is and its colour. */
    record Band(int top, int length, float fraction, int colour) {}

    /** Fills from {@code from} to {@code to} out from the middle on row {@code y}, nudged {@code dx} outward. */
    static void row(GuiGraphics g, int w, boolean left, int y, int from, int to, int dx, int argb) {
        if (to <= from) return;
        int x = CrownLayout.spanStart(w, left, from + dx, to + dx);
        g.fill(x, y, x + (to - from), y + 1, argb);
    }

    /**
     * A band: its track in its own colour in shadow, filled from the cell inward by its fraction, its top row lit;
     * the cell at the tip solid in its colour with the glyph cut in dark ({@code cell} dims it for an empty reading).
     */
    static void band(GuiGraphics g, int w, int h, boolean left, Band b, HudGlyph glyph, int cell, int dx) {
        int track = DuskArt.opaque(Bezel.mix(b.colour(), Dusk.EDGE, TRACK));
        int bar = b.length() - CrownLayout.CELL_W - 1;
        int n = Math.round(bar * Mth.clamp(b.fraction(), 0f, 1f));
        for (int k = 0; k < CrownLayout.BAND_H; k++) {
            int y = b.top() + k, o = CrownLayout.outer(h, y), end = o - CrownLayout.CELL_W - 1;
            row(g, w, left, y, o - b.length() - 1, o + 1, dx, SHADOW);
            row(g, w, left, y, o - b.length(), end, dx, track);
            row(g, w, left, y, end - n, end, dx, k == 0 ? DuskArt.shade(b.colour(), 1.28f, 14) : DuskArt.opaque(b.colour()));
            row(g, w, left, y, o - CrownLayout.CELL_W, o, dx, cell);
        }
        int mid = b.top() + CrownLayout.BAND_H / 2;
        int gx = CrownLayout.glyphX(w, left, CrownLayout.outer(h, mid)) + (left ? -dx : dx);
        HudPlate.glyph(g, gx, b.top(), glyph, DuskArt.argb(Dusk.EDGE, 230));
    }

    /** Shallow cuts at the felt steps. A continuous reading needs no divisions. */
    static void divisions(GuiGraphics g, int w, int h, boolean left, Band b, int dx, int steps) {
        int bar = b.length() - CrownLayout.CELL_W - 1;
        for (int i = 1; i < steps; i++) {
            int n = Math.round(bar * i / (float) steps);
            for (int k = 0; k < 2; k++) {
                int y = b.top() + k, end = CrownLayout.outer(h, y) - CrownLayout.CELL_W - 1;
                row(g, w, left, y, end - n, end - n + 1, dx, DuskArt.opaque(Dusk.EDGE));
            }
        }
    }

    /** A one-pixel mark across the band's bar, {@code at} of it in from the cell (Second Nature's heading). */
    static void mark(GuiGraphics g, int w, int h, boolean left, Band b, float at, int dx, int argb) {
        int bar = b.length() - CrownLayout.CELL_W - 1, n = Mth.clamp(Math.round(bar * at), 1, bar);
        for (int k = 0; k < CrownLayout.BAND_H; k++) {
            int y = b.top() + k, end = CrownLayout.outer(h, y) - CrownLayout.CELL_W - 1;
            row(g, w, left, y, end - n, end - n + 1, dx, argb);
        }
    }

    static int labelOffset(int h, Band b) {
        return CrownLayout.outer(h, b.top() + CrownLayout.BAND_H / 2) + CrownLayout.PAD + CrownLayout.FRAME + 3;
    }

    /** A band's name past its tip, on the outer side, on a dark tag; {@code alpha} fades it. */
    static void label(GuiGraphics g, int w, int h, boolean left, Band b, net.minecraft.network.chat.Component name, int alpha) {
        if (alpha <= 8) return;
        Font font = Minecraft.getInstance().font;
        int mid = b.top() + CrownLayout.BAND_H / 2, tw = font.width(name);
        int from = labelOffset(h, b);
        int x = left ? Math.max(2, w / 2 - from - tw) : Math.min(w - 2 - tw, w / 2 + from), y = mid - 3;
        g.fill(x - 2, y - 1, x + tw + 1, y + 8, DuskArt.argb(Dusk.EDGE, Math.round(alpha * 0.7f)));
        g.drawString(font, name, x, y, DuskArt.argb(Bezel.mix(b.colour(), Dusk.TEXT, 0.55f), Math.max(alpha, 9)), true);
    }

    /**
     * A centre piece's name on a dark tag above the crown, in the piece's colour: {@code align} -1 ends it at
     * {@code x}, 0 centres it, 1 starts it there; {@code alpha} fades it.
     */
    static void tag(GuiGraphics g, net.minecraft.network.chat.Component name, int x, int y, int align, int colour, int alpha) {
        if (alpha <= 8) return;
        Font font = Minecraft.getInstance().font;
        int tw = font.width(name), x0 = align < 0 ? x - tw : align == 0 ? x - tw / 2 : x;
        g.fill(x0 - 2, y - 1, x0 + tw + 1, y + 8, DuskArt.argb(Dusk.EDGE, Math.round(alpha * 0.7f)));
        g.drawString(font, name, x0, y, DuskArt.argb(Bezel.mix(colour, Dusk.TEXT, 0.4f), Math.max(alpha, 9)), true);
    }

    /** The level's spine across the hotbar: ends on the slant, filled left to right with the way to the next level. */
    static void spine(GuiGraphics g, int w, int h, float fraction) {
        int cx = w / 2, y0 = CrownLayout.spineY(h);
        int track = DuskArt.opaque(Bezel.mix(Dusk.GILT, Dusk.EDGE, TRACK));
        for (int k = 0; k < CrownLayout.SPINE_H; k++) {
            int half = CrownLayout.spineHalf(k), y = y0 + k;
            g.fill(cx - half - 1, y, cx + half + 1, y + 1, SHADOW);
            g.fill(cx - half, y, cx + half, y + 1, track);
            int n = Math.round(2 * half * Mth.clamp(fraction, 0f, 1f));
            if (n == 0) continue;
            g.fill(cx - half, y, cx - half + n, y + 1, k == 0 ? DuskArt.opaque(Dusk.GILT_HI) : DuskArt.opaque(Dusk.GILT));
            if (n < 2 * half) g.fill(cx - half + n - 1, y, cx - half + n, y + 1, DuskArt.opaque(0xFFF4D8));
        }
    }

    /** What a centre piece reaches from its centre on row {@code j}. */
    @FunctionalInterface
    interface Shape {
        int half(int j);
    }

    /**
     * A centre piece on the spine, centred {@code at} columns right of the middle (negative: left): a faint shadow, a
     * one-pixel rim in {@code rim} round a flat {@code face}.
     */
    static void piece(GuiGraphics g, int w, int h, int at, Shape shape, int rim, int face) {
        int cx = w / 2 + at, y0 = CrownLayout.pieceY(h), last = CrownLayout.PIECE_H - 1;
        for (int j = 0; j <= last; j++) {
            int half = shape.half(j), y = y0 + j;
            g.fill(cx - half - 1, y, cx + half + 2, y + 1, SHADOW);
            g.fill(cx - half, y, cx + half + 1, y + 1, rim);
            if (j > 0 && j < last && half >= 1) g.fill(cx - half + 1, y, cx + half, y + 1, face);   // 45 degrees: a 1 px rim
        }
    }

    /** The level hex: the character level in the game's font, nothing written before the server has said. */
    static void plaque(GuiGraphics g, int w, int h, int level, int rim, int face, int ink) {
        piece(g, w, h, 0, CrownLayout::plaqueHalf, rim, face);
        if (level <= 0) return;
        Font font = Minecraft.getInstance().font;
        String n = Integer.toString(level);
        g.drawString(font, n, w / 2 - (font.width(n) - 1) / 2, CrownLayout.pieceY(h) + 2, ink, false);
    }

    /** A triangle right of the hex, pointing {@code up} or down, {@code text} in small digits by its wide side. */
    static void triangle(GuiGraphics g, int w, int h, int at, boolean up, int rim, int face, String text, int ink) {
        piece(g, w, h, at, j -> CrownLayout.triHalf(j, up), rim, face);
        tiny(g, text, w / 2 + at, CrownLayout.pieceY(h) + (up ? CrownLayout.PIECE_H - 6 : 1), ink);
    }

    /** The diamond left of the hex, {@code text} in small digits in its middle. */
    static void gem(GuiGraphics g, int w, int h, int rim, int face, String text, int ink) {
        piece(g, w, h, -CrownLayout.GEM_AT, CrownLayout::gemHalf, rim, face);
        tiny(g, text, w / 2 - CrownLayout.GEM_AT, CrownLayout.pieceY(h) + CrownLayout.MID_ROW - 2, ink);
    }

    static final net.minecraft.resources.ResourceLocation CREST = sprite("crest"), FINIAL = sprite("finial"),
            STRIP = sprite("strip");

    static net.minecraft.resources.ResourceLocation sprite(String name) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core", "hud/crown/" + name);
    }

    /**
     * The plate and its border, under everything else: a dark panel over the whole crown so no gap between pieces is
     * dead space, a gilt border along its top and slanted ends (the outermost pixel in shade, the inner lit) and a gilt
     * foot on the hotbar's edge. The top border is the drawn filigree strip, tiled, when the pack has it.
     */
    static void frame(GuiGraphics g, int w, int h, int leftRows, int rightRows) {
        int cx = w / 2, top = CrownLayout.plateTop(h), foot = CrownLayout.plateFoot(h), b = CrownLayout.FRAME;
        int panel = DuskArt.argb(Dusk.PANEL, 225), lit = DuskArt.opaque(Dusk.GILT), hi = DuskArt.opaque(Dusk.GILT_HI);
        int shade = DuskArt.opaque(Dusk.GILT_DIM);
        for (int y = top; y <= foot; y++) {
            int half = CrownLayout.plateHalf(h, y);
            if (y < top + b || y == foot) {
                g.fill(cx - half, y, cx + half, y + 1, y == top || y == foot ? shade : lit);
                continue;
            }
            g.fill(cx - half + b, y, cx + half - b, y + 1, panel);
            g.fill(cx - half, y, cx - half + 1, y + 1, shade);
            g.fill(cx + half - 1, y, cx + half, y + 1, shade);
            g.fill(cx - half + 1, y, cx - half + b, y + 1, hi);
            g.fill(cx + half - b, y, cx + half - 1, y + 1, hi);
        }
        if (Bezel.hasSprite(STRIP)) {
            int half = CrownLayout.plateHalf(h, top + b - 1) - b;
            g.blitSprite(STRIP, cx - half, top - 1, 2 * half, CrownLayout.FRAME + 2);   // one row proud of the plate, clear of the band
        }
        block(g, w, h, true, leftRows);
        block(g, w, h, false, rightRows);
    }

    /**
     * A wing's raised block behind its secondary bands ({@link CrownLayout#blockTop}): panel inside, the gilt border
     * on its top and both slanted sides, running down into the plate's top border so the two read as one frame.
     */
    static void block(GuiGraphics g, int w, int h, boolean left, int rows) {
        if (rows == 0) return;
        int top = CrownLayout.blockTop(h, rows), join = CrownLayout.plateTop(h) + CrownLayout.FRAME, b = CrownLayout.FRAME;
        int panel = DuskArt.argb(Dusk.PANEL, 225), lit = DuskArt.opaque(Dusk.GILT), hi = DuskArt.opaque(Dusk.GILT_HI);
        int shade = DuskArt.opaque(Dusk.GILT_DIM);
        for (int y = top; y < join; y++) {
            int in = CrownLayout.blockInner(h, y), out = CrownLayout.plateHalf(h, y);
            if (y < top + b) {
                row(g, w, left, y, in, out, 0, y == top ? shade : lit);
                continue;
            }
            row(g, w, left, y, in + b, out - b, 0, panel);
            row(g, w, left, y, in, in + 1, 0, shade);
            row(g, w, left, y, in + 1, in + b, 0, hi);
            row(g, w, left, y, out - b, out - 1, 0, hi);
            row(g, w, left, y, out - 1, out, 0, shade);
        }
    }

    /**
     * The drawn ornaments, over everything: the crest on the hex, a finial at each wing's end, a cap at each end of
     * the spine; the left ones mirrored. Missing art leaves the plain frame, and the crest falls back to a gilt gem.
     */
    static void ornaments(GuiGraphics g, int w, int h, int leftRows, int rightRows) {
        int cx = w / 2, top = CrownLayout.plateTop(h);
        if (Bezel.hasSprite(CREST)) {
            g.blitSprite(CREST, cx - CrownLayout.CREST_W / 2, top - CrownLayout.CREST_H + CrownLayout.FRAME + 1,
                    CrownLayout.CREST_W, CrownLayout.CREST_H);
        } else {
            DuskArt.diamond(g, cx, top, 3, DuskArt.opaque(Dusk.EDGE));
            DuskArt.diamond(g, cx, top, 2, DuskArt.opaque(Dusk.GILT_HI));
        }
        if (!Bezel.hasSprite(FINIAL)) return;
        for (boolean left : new boolean[]{true, false}) {   // on each wing's highest corner, laid along its slanted end
            int y = CrownLayout.blockTop(h, left ? leftRows : rightRows) - 1, at = CrownLayout.finialAt(h, y);
            if (left) mirroredOnly(g, w, FINIAL, at, y, CrownLayout.FINIAL_W, CrownLayout.FINIAL_H);
            else g.blitSprite(FINIAL, w / 2 + at, y, CrownLayout.FINIAL_W, CrownLayout.FINIAL_H);
        }
    }

    /** {@code sprite}'s mirror image, its far edge {@code from} columns left of the middle. */
    static void mirroredOnly(GuiGraphics g, int w, net.minecraft.resources.ResourceLocation sprite, int from, int y, int sw, int sh) {
        g.pose().pushPose();
        g.pose().translate(w / 2 - from, y, 0);
        g.pose().scale(-1f, 1f, 1f);
        g.blitSprite(sprite, 0, 0, sw, sh);
        g.pose().popPose();
    }

    /** Digits 3 x 5 and a 1-wide point, for figures in the HUD's small shapes, where the game's font won't fit. */
    static final String[] DIGITS = {"####.##.##.####", ".#.##..#..#.###", "###..#####..###", "###..#.##..####",
            "#.##.####..#..#", "####..###..####", "####..####.####", "###..#..#.#..#.", "####.#####.####",
            "####.####..####"};

    private static final int[][] DIGIT_ROWS = digitRows();

    private static int[][] digitRows() {
        int[][] rows = new int[DIGITS.length][5];
        for (int d = 0; d < DIGITS.length; d++) {
            for (int k = 0; k < 15; k++) if (DIGITS[d].charAt(k) == '#') rows[d][k / 3] |= 1 << (k % 3);
        }
        return rows;
    }

    /** {@code text} (digits and points) in {@link #DIGITS}, centred on {@code cx}, its top at {@code y}, shadowed. */
    static void tiny(GuiGraphics g, String text, int cx, int y, int ink) {
        int width = -1;
        for (int i = 0; i < text.length(); i++) width += text.charAt(i) == '.' ? 2 : 4;
        int x = cx - width / 2, shadow = DuskArt.argb(Dusk.EDGE, 200);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '.') {
                g.fill(x + 1, y + 5, x + 2, y + 6, shadow);
                g.fill(x, y + 4, x + 1, y + 5, ink);
                x += 2;
                continue;
            }
            if (c < '0' || c > '9') continue;
            int[] rows = DIGIT_ROWS[c - '0'];
            DuskArt.bitmap(g, x + 1, y + 1, rows, 3, 5, shadow);
            DuskArt.bitmap(g, x, y, rows, 3, 5, ink);
            x += 4;
        }
    }
}
