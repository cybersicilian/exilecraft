package com.cybersicilian.exile.rules.knapping;

import com.cybersicilian.exile.rules.forging.ForgeQuality;

/**
 * Whittling and carving at the pixel: a {@link PixelMask} of stock is cut down to the piece, and the piece's pattern
 * is the part's own item sprite, so every cell is a pixel of the finished item (Ian, 2026-11-29: "it should match the
 * pixels").
 * <ul>
 *   <li><b>The blank</b> is the piece grown by {@link #MARGIN} pixels: a rough-cut stick, trimmed to the line.</li>
 *   <li><b>A cut into the piece nicks it</b>: that pixel is gone from the item. {@link #SPLIT_AT} nicks split it.</li>
 *   <li><b>Wood has a grain</b> along the piece's long axis ({@link #grainOf}). A cut with wood still on both sides
 *       along the grain tears the next pixel along it off too, and the piece's pixels beside the tear come out
 *       {@code rough} (splintered). Waste enclosed between retained pixels can be pared cleanly. Cut each fibre
 *       from its outer end inward and nothing tears. Bone has no grain.</li>
 *   <li><b>A stroke</b> (use held and swept) cuts every cell on the line between two hits, in order.</li>
 * </ul>
 * The piece is done when no stock outside it is left. Its record is what the item shows: the missing pixels and the
 * rough ones. Its grade: {@link ForgeQuality#SUPERIOR} clean, {@link ForgeQuality#FINE} torn but not nicked, then a
 * grade down per nick.
 */
public final class CarveGrid {
    /** Nicks that split the piece. */
    public static final int SPLIT_AT = 3;
    /** How far the blank stands proud of the piece. */
    public static final int MARGIN = 2;
    /** The most cells one stroke cuts (a longer sweep is clipped: no cutting across the bench in a tick). */
    public static final int MAX_STROKE = 8;

    /** Which way the fibres run; {@code dx, dy} is one step along them (y grows downward, as in a sprite). */
    public enum Grain {
        NONE(0, 0), ACROSS(1, 0), DOWN(0, 1), RISING(1, -1), FALLING(1, 1);

        public final int dx;
        public final int dy;

        Grain(int dx, int dy) {
            this.dx = dx;
            this.dy = dy;
        }
    }

    /** A piece on the bench: its pattern, the stock left, the pixels roughened by tears, whether anything tore. */
    public record Work(PixelMask piece, PixelMask stock, PixelMask rough, boolean tore, Grain grain) {
        /** A fresh blank for {@code piece}; {@code grained} for wood. */
        public static Work lay(PixelMask piece, boolean grained) {
            return new Work(piece, piece.grow(MARGIN), PixelMask.EMPTY, false, grained ? grainOf(piece) : Grain.NONE);
        }

        /** The piece's pixels cut or torn away. */
        public PixelMask missing() {
            return piece.andNot(stock);
        }

        public int nicks() {
            return missing().count();
        }

        public boolean done() {
            return stock.andNot(piece).isEmpty();
        }
    }

    /** What a cut or stroke did, and the work after it; {@code tore} is whether the grain tore during it. */
    public record Cut(KnapGrid.Outcome outcome, Work work, boolean tore) {
    }

    private CarveGrid() {
    }

    /** Cuts the cell at (x, y). */
    public static Cut cut(Work w, int x, int y) {
        if (!w.stock().has(x, y)) {
            return new Cut(KnapGrid.Outcome.EMPTY, w, false);
        }
        PixelMask stock = w.stock().without(x, y);
        PixelMask rough = w.rough();
        Grain g = w.grain();
        boolean enclosedWaste = g != Grain.NONE && !w.piece().has(x, y)
                && boundedByPiece(w.piece(), x, y, g.dx, g.dy)
                && boundedByPiece(w.piece(), x, y, -g.dx, -g.dy);
        boolean tore = g != Grain.NONE && !enclosedWaste
                && w.stock().has(x - g.dx, y - g.dy) && w.stock().has(x + g.dx, y + g.dy);
        if (tore) {
            int tx = x + g.dx;
            int ty = y + g.dy;
            stock = stock.without(tx, ty);
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (w.piece().has(tx + dx, ty + dy) && stock.has(tx + dx, ty + dy)) {
                        rough = rough.with(tx + dx, ty + dy);
                    }
                }
            }
        }
        Work after = new Work(w.piece(), stock, rough, w.tore() || tore, g);
        return new Cut(outcome(after), after, tore);
    }

    /** A single shallow cut, without following the grain into the pattern. Never remove part material. */
    public static Cut pareWaste(Work w, int x, int y) {
        if (!PixelMask.inGrid(x, y) || w.piece().has(x, y) || !w.stock().has(x, y))
            return new Cut(KnapGrid.Outcome.EMPTY, w, false);
        Work after = new Work(w.piece(), w.stock().without(x, y), w.rough(), w.tore(), w.grain());
        return new Cut(outcome(after), after, false);
    }

    private static boolean boundedByPiece(PixelMask piece, int x, int y, int dx, int dy) {
        for (x += dx, y += dy; x >= 0 && x < PixelMask.SIZE && y >= 0 && y < PixelMask.SIZE; x += dx, y += dy) {
            if (piece.has(x, y)) return true;
        }
        return false;
    }

    /**
     * Cuts every cell on the line from (x0, y0) to (x1, y1), start included, in order, up to {@link #MAX_STROKE}
     * cells; it stops early when the piece splits or is done.
     */
    public static Cut stroke(Work w, int x0, int y0, int x1, int y1) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        int x = x0;
        int y = y0;
        Work work = w;
        boolean tore = false;
        boolean any = false;
        for (int n = 0; n < MAX_STROKE; n++) {
            Cut c = cut(work, x, y);
            if (c.outcome() != KnapGrid.Outcome.EMPTY) {
                any = true;
                work = c.work();
                tore |= c.tore();
                if (c.outcome() != KnapGrid.Outcome.CHIPPED) {
                    return new Cut(c.outcome(), work, tore);
                }
            }
            if (x == x1 && y == y1) {
                break;
            }
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y += sy;
            }
        }
        return new Cut(any ? KnapGrid.Outcome.CHIPPED : KnapGrid.Outcome.EMPTY, work, tore);
    }

    private static KnapGrid.Outcome outcome(Work w) {
        if (w.nicks() >= SPLIT_AT) {
            return KnapGrid.Outcome.RUINED;
        }
        return w.done() ? KnapGrid.Outcome.DONE : KnapGrid.Outcome.CHIPPED;
    }

    /** The piece's long axis, to the nearest eighth of a turn: the way a stick's fibres run through it. */
    public static Grain grainOf(PixelMask piece) {
        double n = 0;
        double sx = 0;
        double sy = 0;
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (piece.has(x, y)) {
                    n++;
                    sx += x;
                    sy += y;
                }
            }
        }
        if (n < 2) {
            return Grain.ACROSS;
        }
        double mx = sx / n;
        double my = sy / n;
        double xx = 0;
        double yy = 0;
        double xy = 0;
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (piece.has(x, y)) {
                    xx += (x - mx) * (x - mx);
                    yy += (y - my) * (y - my);
                    xy += (x - mx) * (y - my);
                }
            }
        }
        double degrees = Math.toDegrees(0.5 * Math.atan2(2 * xy, xx - yy));   // -90..90, y down
        int octant = (int) Math.round(degrees / 45.0);
        return switch (octant) {
            case 1 -> Grain.FALLING;
            case -1 -> Grain.RISING;
            case 2, -2 -> Grain.DOWN;
            default -> Grain.ACROSS;
        };
    }

    /**
     * The grade of a finished piece.
     *
     * @param nicks      the piece's pixels cut or torn away
     * @param clean      no tear at all
     * @param masterwork whether the carver's masterwork chance came up (only a clean piece takes it)
     */
    public static ForgeQuality grade(int nicks, boolean clean, boolean masterwork) {
        if (nicks <= 0) {
            if (!clean) {
                return ForgeQuality.FINE;
            }
            return masterwork ? ForgeQuality.MASTERWORK : ForgeQuality.SUPERIOR;
        }
        return nicks == 1 ? ForgeQuality.PLAIN : ForgeQuality.ROUGH;
    }
}
