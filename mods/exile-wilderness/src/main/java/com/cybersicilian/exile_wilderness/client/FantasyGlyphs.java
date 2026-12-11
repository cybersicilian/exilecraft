package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.world.atlas.AtlasContents;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The fantasy map's little drawings over the painted sheets (#3207, after tools/fantasy-map's glyphs.js): trees on
 * forest, peaks on stone and snow, dunes on sand, mesas on badlands, a tuft now and then on grass. They stand on a
 * lattice fixed to the ground, a power of two blocks apart so they keep their places as the plate pans and keep about
 * {@value #SPACING} pixels apart whatever the zoom; each point is nudged and kept or dropped by its own hash, so the
 * pattern reads as drawn by hand and never swims. Drawn in pixel strokes at one size, like the plate's names.
 */
final class FantasyGlyphs {
    private static final int SPACING = 11;
    private static final int INK = 0xFF3B2A18, SHADE = 0x803B2A18, PALE = 0xFFF4ECD6, LEAF = 0xFF5E6B3A, SAND = 0xFF9C7A48,
            MESA = 0xFF9A5A36;

    private FantasyGlyphs() {}

    /** Draws the glyphs over the plate {@code p} (x0, y0, x1, y1), centred on block (cx, cz) at {@code ppb} pixels a block. */
    static void draw(GuiGraphics g, int[] p, List<AtlasContents.Sheet> sheets, String dim, double cx, double cz, float ppb) {
        int step = 1;
        while (step * ppb < SPACING) step <<= 1;
        float midX = (p[0] + p[2]) / 2f, midY = (p[1] + p[3]) / 2f;
        double west = cx - (midX - p[0]) / ppb, north = cz - (midY - p[1]) / ppb;
        double east = cx + (p[2] - midX) / ppb, south = cz + (p[3] - midY) / ppb;
        long i0 = (long) Math.floor(west / step) - 1, i1 = (long) Math.ceil(east / step) + 1;
        long j0 = (long) Math.floor(north / step) - 1, j1 = (long) Math.ceil(south / step) + 1;
        for (long j = j0; j <= j1; j++) {
            for (long i = i0; i <= i1; i++) {
                int h = hash(i, j, step);
                double bx = (i + ((h & 0xFF) / 255.0 - 0.5) * 0.6) * step;
                double bz = (j + ((h >> 8 & 0xFF) / 255.0 - 0.5) * 0.6) * step;
                byte ground = groundAt(sheets, dim, bx, bz);
                float roll = (h >>> 16 & 0xFFFF) / 65535f;
                int x = Math.round(midX + (float) ((bx - cx) * ppb)), y = Math.round(midY + (float) ((bz - cz) * ppb));
                if (x < p[0] + 4 || x > p[2] - 4 || y < p[1] + 6 || y > p[3] - 2) continue;
                switch (ground) {
                    case FantasySheets.FOREST -> { if (roll < 0.85f) tree(g, x, y); }
                    case FantasySheets.STONE -> { if (roll < 0.6f) peak(g, x, y, false); }
                    case FantasySheets.SNOW -> { if (roll < 0.35f) peak(g, x, y, true); }
                    case FantasySheets.SAND -> { if (roll < 0.3f) dune(g, x, y); }
                    case FantasySheets.BADLANDS -> { if (roll < 0.45f) mesa(g, x, y); }
                    case FantasySheets.GRASS -> { if (roll < 0.12f) tuft(g, x, y); }
                    default -> {}
                }
            }
        }
    }

    /** The ground under block (x, z) on the most detailed painted sheet that has seen it. */
    private static byte groundAt(List<AtlasContents.Sheet> sheets, String dim, double x, double z) {
        byte best = FantasySheets.NONE;
        int bestScale = Integer.MAX_VALUE;
        for (AtlasContents.Sheet s : sheets) {
            if (s.scale() >= bestScale || !s.covers(dim, x, z)) continue;
            FantasySheets.Painted p = FantasySheets.get(s);
            if (p == null) continue;
            byte here = FantasySheets.ground(s, p, x, z);
            if (here != FantasySheets.NONE) {
                best = here;
                bestScale = s.scale();
            }
        }
        return best;
    }

    private static int hash(long i, long j, int step) {
        long h = i * 0x9E3779B97F4A7C15L ^ j * 0xC2B2AE3D27D4EB4FL ^ step * 0x165667B19E3779F9L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        return (int) (h ^ h >>> 32);
    }

    /** A round-topped tree: a canopy of three rows over a trunk, lit on its left. */
    private static void tree(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 6, x + 2, y - 5, INK);
        g.fill(x - 2, y - 5, x + 3, y - 2, INK);
        g.fill(x - 1, y - 5, x + 2, y - 3, LEAF);
        g.fill(x - 1, y - 5, x, y - 4, PALE);
        g.fill(x, y - 2, x + 1, y + 1, INK);
    }

    /** A peak: an inked ridge, its east face shaded, a snowcap when it is snow. */
    private static void peak(GuiGraphics g, int x, int y, boolean snow) {
        for (int r = 0; r < 5; r++) {
            int yy = y - 5 + r;
            g.fill(x - r, yy, x - r + 1, yy + 1, INK);
            g.fill(x + r, yy, x + r + 1, yy + 1, INK);
            if (r > 1) g.fill(x + 1, yy, x + r, yy + 1, SHADE);
        }
        if (snow) g.fill(x - 1, y - 4, x + 1, y - 3, PALE);
        g.fill(x - 5, y, x + 6, y + 1, SHADE);
    }

    /** Two dune crests. */
    private static void dune(GuiGraphics g, int x, int y) {
        g.fill(x - 3, y - 1, x, y, SAND);
        g.fill(x, y - 2, x + 2, y - 1, SAND);
        g.fill(x + 2, y - 1, x + 4, y, SAND);
    }

    /** A flat-topped mesa. */
    private static void mesa(GuiGraphics g, int x, int y) {
        g.fill(x - 2, y - 4, x + 3, y - 3, INK);
        g.fill(x - 3, y - 3, x + 4, y, MESA);
        g.fill(x - 3, y - 3, x - 2, y, INK);
        g.fill(x + 3, y - 3, x + 4, y, INK);
        g.fill(x - 4, y, x + 5, y + 1, SHADE);
    }

    /** Three blades of grass. */
    private static void tuft(GuiGraphics g, int x, int y) {
        g.fill(x - 2, y - 1, x - 1, y, SHADE);
        g.fill(x, y - 2, x + 1, y, SHADE);
        g.fill(x + 2, y - 1, x + 3, y, SHADE);
    }
}
