package com.cybersicilian.exile_core.ui.client.dusk;

import java.util.ArrayList;
import java.util.List;

/**
 * Re-inks a vanilla-style grey GUI texture as a dusk panel (docs/feedback.md § The look of a screen): flat dark panel,
 * one gilt hairline, flat wells, cream marks. Nearly every mod draws its screens in vanilla's five greys, so one pass
 * over the greys restyles them all; a coloured pixel is art and stays as it is. Plain arrays of ARGB in and out, with
 * no game types, so it runs in a unit test and over the pack's jars offline (tools/gui/DuskSheet.java).
 */
public final class DuskInk {
    /** Vanilla's greys: outline, a well's shade, a panel's shade, a well, the panel, the light edge. */
    private static final int BLACK = 0, SHADE = 1, BEVEL = 2, WELL = 3, PANEL = 4, LIGHT = 5, COLOUR = 6, CLEAR = 7;

    /** A piece at least this big is a panel and carries the hairline; a smaller one is a button or a mark. */
    private static final int PANEL_W = 100, PANEL_H = 60;
    /** A sprite is stretched over a panel from its edges, so a smaller one is a panel already. */
    private static final int SPRITE_PANEL = 48;
    /** The hairline's distance from the panel's edge (the edge is 1), and how far from a corner it starts. */
    private static final int LINE = 4, CORNER = 6;
    /** A slot's inside, in pixels. */
    private static final int SLOT = 16;
    /** Larger textures are pictures (a guidebook's screenshot), not screens. */
    private static final int LARGEST = 512;

    private DuskInk() {}

    /** Whether a texture is drawn in vanilla's greys, so that inking it is right. */
    public static boolean isGrey(int[] argb, int w, int h, boolean sprite) {
        if (w > LARGEST || h > LARGEST) return false;
        int opaque = 0, panel = 0, well = 0, edge = 0;
        for (int p : argb) {
            if (p >>> 24 < 8) continue;
            opaque++;
            switch (p & 0xFFFFFF) {
                case 0xC6C6C6 -> panel++;
                case 0x8B8B8B -> well++;
                case 0x373737, 0x555555, 0xFFFFFF -> edge++;
                default -> {}
            }
        }
        if (opaque == 0) return false;
        if (sprite) return panel + well >= 24 && (panel + well) * 100 >= opaque * 12 && panel + well + edge >= opaque / 5;
        return panel >= 400 && panel * 50 >= opaque && well + edge >= 40
                || well >= 1000 && well * 5 >= opaque && edge * 20 >= well;
    }

    /** The texture in dusk, as a new array. */
    public static int[] ink(int[] argb, int w, int h, boolean sprite) {
        int[] kind = new int[argb.length];
        for (int i = 0; i < argb.length; i++) kind[i] = kind(argb[i]);
        boolean[] well = wells(kind, w, h);
        int[] piece = new int[argb.length];
        List<int[]> boxes = pieces(kind, w, h, piece);
        int[] depth = depth(kind, w, h);
        Look[] looks = looks(kind, depth, piece, boxes, sprite);
        int[] out = new int[argb.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (kind[i] == CLEAR || kind[i] == COLOUR) {
                    out[i] = argb[i];
                    continue;
                }
                int[] box = boxes.get(piece[i]);
                Look look = looks[piece[i]];
                int c = colour(kind, well, depth[i], i, x, y, w, h, look);
                if (look == Look.PANEL && depth[i] == LINE && !well[i] && kind[i] != BLACK && awayFromCorner(box, x, y)) c = Dusk.LINE;
                out[i] = argb[i] & 0xFF000000 | c & 0xFFFFFF;
            }
        }
        for (int k = 0; k < looks.length; k++) if (looks[k] == Look.PANEL) corners(out, kind, depth, w, boxes.get(k));
        return out;
    }

    /** What a piece is: a framed panel, a button, a bare patch of a panel, or a mark (an arrow that fills). */
    private enum Look { PANEL, BUTTON, PATCH, MARK }

    private static Look[] looks(int[] kind, int[] depth, int[] piece, List<int[]> boxes, boolean sprite) {
        int[] size = new int[boxes.size()], light = new int[size.length], edge = new int[size.length], bare = new int[size.length];
        for (int i = 0; i < kind.length; i++) {
            if (kind[i] == CLEAR) continue;
            int k = piece[i];
            size[k]++;
            if (kind[i] == LIGHT) light[k]++;
            if (depth[i] != 1) continue;
            edge[k]++;
            if (kind[i] == PANEL) bare[k]++;
        }
        Look[] looks = new Look[size.length];
        for (int k = 0; k < looks.length; k++) {
            int[] b = boxes.get(k);
            looks[k] = bare[k] * 2 >= edge[k] ? Look.PATCH
                    : b[2] - b[0] + 1 >= (sprite ? SPRITE_PANEL : PANEL_W)
                            && b[3] - b[1] + 1 >= (sprite ? SPRITE_PANEL : PANEL_H) ? Look.PANEL
                    : light[k] * 3 >= size[k] ? Look.MARK : Look.BUTTON;
        }
        return looks;
    }

    private static int kind(int argb) {
        if (argb >>> 24 < 8) return CLEAR;
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        if (Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 3) return COLOUR;
        if (g < 0x20) return BLACK;
        if (g < 0x46) return SHADE;
        if (g < 0x6E) return BEVEL;
        if (g < 0xA8) return WELL;
        return g < 0xDC ? PANEL : LIGHT;
    }

    private static int colour(int[] kind, boolean[] well, int depth, int i, int x, int y, int w, int h, Look look) {
        boolean rim = look == Look.PANEL && depth <= 3;   // the panel's own bevel, flattened into it
        return switch (kind[i]) {
            case BLACK -> Dusk.EDGE;
            case SHADE -> rim ? Dusk.PANEL : Dusk.SLOT_EDGE;
            case BEVEL -> rim ? Dusk.PANEL : look == Look.BUTTON ? Dusk.BUTTON_DARK : Dusk.MARK;
            case WELL -> well[i] ? Dusk.SLOT : Dusk.MARK;
            case PANEL -> look == Look.BUTTON ? Dusk.BUTTON : Dusk.PANEL;
            default -> rim ? Dusk.PANEL : look == Look.PANEL || byWell(well, x, y, w, h) ? Dusk.SLOT_EDGE
                    : look == Look.BUTTON ? Dusk.BUTTON_LIT : Dusk.TEXT;
        };
    }

    /** Whether a light pixel is a well's lit edge: it touches the well. */
    private static boolean byWell(boolean[] well, int x, int y, int w, int h) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx, ny = y + dy;
                if (nx >= 0 && ny >= 0 && nx < w && ny < h && well[ny * w + nx]) return true;
            }
        }
        return false;
    }

    /** The well-grey areas that are wells (broad and filled) rather than marks drawn in the same grey. */
    private static boolean[] wells(int[] kind, int w, int h) {
        boolean[] well = new boolean[kind.length];
        boolean[] seen = new boolean[kind.length];
        int[] stack = new int[kind.length];
        for (int start = 0; start < kind.length; start++) {
            if (seen[start] || kind[start] != WELL) continue;
            int top = 0, n = 0, x0 = w, y0 = h, x1 = 0, y1 = 0;
            List<Integer> found = new ArrayList<>();
            stack[top++] = start;
            seen[start] = true;
            while (top > 0) {
                int i = stack[--top], x = i % w, y = i / w;
                found.add(i);
                n++;
                x0 = Math.min(x0, x);
                y0 = Math.min(y0, y);
                x1 = Math.max(x1, x);
                y1 = Math.max(y1, y);
                top = push(kind, seen, stack, top, w, h, x, y, true);
            }
            int bw = x1 - x0 + 1, bh = y1 - y0 + 1;
            if (Math.min(bw, bh) >= 5 && Math.max(bw, bh) >= 12 && n * 10 >= bw * bh * 7) for (int i : found) well[i] = true;
        }
        slots(kind, well, w, h);
        return well;
    }

    /** Every slot-sized square whose rim is all well grey, whatever it is joined to or holds: a slot with a mark in it. */
    private static void slots(int[] kind, boolean[] well, int w, int h) {
        for (int y = 0; y + SLOT <= h; y++) {
            for (int x = 0; x + SLOT <= w; x++) {
                if (!rim(kind, w, x, y)) continue;
                for (int j = y; j < y + SLOT; j++) {
                    for (int i = x; i < x + SLOT; i++) if (kind[j * w + i] == WELL) well[j * w + i] = true;
                }
            }
        }
    }

    private static boolean rim(int[] kind, int w, int x, int y) {
        for (int k = 0; k < SLOT; k++) {
            if (kind[y * w + x + k] != WELL || kind[(y + SLOT - 1) * w + x + k] != WELL
                    || kind[(y + k) * w + x] != WELL || kind[(y + k) * w + x + SLOT - 1] != WELL) return false;
        }
        return true;
    }

    private static int push(int[] kind, boolean[] seen, int[] stack, int top, int w, int h, int x, int y, boolean wells) {
        for (int k = 0; k < 4; k++) {
            int nx = x + (k == 0 ? 1 : k == 1 ? -1 : 0), ny = y + (k == 2 ? 1 : k == 3 ? -1 : 0);
            if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
            int j = ny * w + nx;
            if (seen[j] || (wells ? kind[j] != WELL : kind[j] == CLEAR)) continue;
            seen[j] = true;
            stack[top++] = j;
        }
        return top;
    }

    /** The texture's separate opaque pieces as boxes {x0, y0, x1, y1}; {@code piece} gets each pixel's piece. */
    private static List<int[]> pieces(int[] kind, int w, int h, int[] piece) {
        List<int[]> boxes = new ArrayList<>();
        boolean[] seen = new boolean[kind.length];
        int[] stack = new int[kind.length];
        for (int start = 0; start < kind.length; start++) {
            if (seen[start] || kind[start] == CLEAR) continue;
            int[] box = {w, h, 0, 0};
            int top = 0;
            stack[top++] = start;
            seen[start] = true;
            while (top > 0) {
                int i = stack[--top], x = i % w, y = i / w;
                piece[i] = boxes.size();
                box[0] = Math.min(box[0], x);
                box[1] = Math.min(box[1], y);
                box[2] = Math.max(box[2], x);
                box[3] = Math.max(box[3], y);
                top = push(kind, seen, stack, top, w, h, x, y, false);
            }
            boxes.add(box);
        }
        return boxes;
    }

    private static boolean awayFromCorner(int[] b, int x, int y) {
        return Math.min(x - b[0], b[2] - x) >= CORNER || Math.min(y - b[1], b[3] - y) >= CORNER;
    }

    /** How deep in its piece each opaque pixel lies: 1 at the edge, counting diagonals, to 5 for anything deeper. */
    private static int[] depth(int[] kind, int w, int h) {
        int[] d = new int[kind.length];
        for (int i = 0; i < d.length; i++) d[i] = kind[i] == CLEAR ? 0 : LINE + 1;
        for (int step = 1; step <= LINE; step++) {
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if (d[i] <= step) continue;
                    if (touches(d, w, h, x, y, step - 1)) d[i] = step;
                }
            }
        }
        return d;
    }

    private static boolean touches(int[] d, int w, int h, int x, int y, int at) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx, ny = y + dy;
                if (nx < 0 || ny < 0 || nx >= w || ny >= h ? at == 0 : d[ny * w + nx] == at) return true;
            }
        }
        return false;
    }

    /** A small gilt diamond where the hairlines would meet, at each corner that is panel. */
    private static void corners(int[] out, int[] kind, int[] depth, int w, int[] b) {
        for (int k = 0; k < 4; k++) {
            int cx = k % 2 == 0 ? b[0] + LINE : b[2] - LINE, cy = k < 2 ? b[1] + LINE : b[3] - LINE;
            int c = cy * w + cx;
            if (kind[c] != PANEL && kind[c] != LIGHT && kind[c] != BEVEL || depth[c] < 3) continue;
            for (int i : new int[]{c, c - 1, c + 1, c - w, c + w}) out[i] = out[i] & 0xFF000000 | Dusk.GILT;
        }
    }
}
