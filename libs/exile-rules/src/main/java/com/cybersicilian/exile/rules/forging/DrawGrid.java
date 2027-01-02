package com.cybersicilian.exile.rules.forging;

import com.cybersicilian.exile.rules.knapping.PixelMask;

/**
 * Drawing the metal out (#409): the part's own 16x16 sprite is chalked on the anvil, with the hot lump at its root,
 * and every blow lands on one pixel of it. A blow inside the line where there is no metal yet pushes metal from the
 * lump toward it, {@link #PUSH} pixels at a time, each onto the edge of the metal nearest the blow. A blow on a pixel
 * already full thins it, and a second one there tears it through; a blow just over the line throws a burr, which costs
 * metal; a blow below working heat cracks the pixel it lands on (a metal that work-hardens takes it, but it counts
 * twice). The piece is done when no pixel of it is left to reach or the lump is spent, and every pixel it never got is
 * missing on the part. The grade is the blows (the fewest that could have done it over those struck) capped by the
 * marks: thinning or burrs at most Fine, one pixel missing Plain, more Rough.
 */
public final class DrawGrid {
    /** Pixels of metal one good blow moves. */
    public static final int PUSH = 3;
    /** The lump's share of the piece, laid at the root before the first blow. */
    public static final double LUMP_SHARE = 0.25;
    /**
     * A smeltery blank's share (#301): the cast has run the metal roughly into the part's shape, so more of it lies in
     * place before the first blow and less is left to draw.
     */
    public static final double CAST_SHARE = 0.6;
    /** Metal beyond what the piece needs: room for a burr or two. */
    public static final int SLACK = 2;

    /** The metal's heat at a blow, as far as the blow cares. */
    public enum Temp { WORKING, WORK_HARDENING, TOO_COLD }

    /** What one blow did. */
    public enum Mark { DREW, THINNED, CRACKED, BURRED, MISSED }

    /**
     * A piece on the anvil.
     *
     * @param piece    the part's pixels, the chalked outline
     * @param root     where the lump sits, as {@code y * 16 + x}
     * @param metal    the pixels metal has reached
     * @param thin     pixels of metal struck when already full
     * @param burrs    metal thrown over the line
     * @param cracked  pixels cracked or torn through, never filled again
     * @param reserve  metal left in the lump, in pixels
     * @param blows    blows struck, a work-hardening one counting twice
     * @param minBlows the fewest blows that could finish it
     */
    public record Work(PixelMask piece, int root, PixelMask metal, PixelMask thin, PixelMask burrs,
                       PixelMask cracked, int reserve, int blows, int minBlows) {
        /** The piece laid on the anvil: its lump, the first quarter of it out from the root, already in place. */
        public static Work lay(PixelMask piece, int rootX, int rootY) {
            return lay(piece, rootX, rootY, LUMP_SHARE);
        }

        /** A cast blank: {@link #CAST_SHARE} of the piece already in place out from the root, the rest to draw. */
        public static Work cast(PixelMask piece, int rootX, int rootY) {
            return lay(piece, rootX, rootY, CAST_SHARE);
        }

        private static Work lay(PixelMask piece, int rootX, int rootY, double share) {
            int root = closest(piece, rootX, rootY);
            int lump = Math.min(piece.count(), Math.max(1, (int) Math.round(piece.count() * share)));
            PixelMask metal = PixelMask.EMPTY;
            if (root >= 0) {
                metal = metal.with(root % PixelMask.SIZE, root / PixelMask.SIZE);
                while (metal.count() < lump) {
                    PixelMask before = metal;
                    metal = metal.or(metal.grow(1).and(piece));
                    if (metal.count() > lump) {
                        metal = trim(before, metal, lump, root);
                    }
                    if (metal.equals(before)) {
                        break;
                    }
                }
            }
            int toDraw = piece.count() - metal.count();
            return new Work(piece, Math.max(root, 0), metal, PixelMask.EMPTY, PixelMask.EMPTY, PixelMask.EMPTY,
                    toDraw + SLACK, 0, (toDraw + PUSH - 1) / PUSH);
        }

        /** Metal the lump started with, beyond what was already laid: for drawing it shrink. */
        public static int startReserve(PixelMask piece) {
            int lump = Math.min(piece.count(), Math.max(1, (int) Math.round(piece.count() * LUMP_SHARE)));
            return piece.count() - lump + SLACK;
        }

        public int rootX() {
            return root % PixelMask.SIZE;
        }

        public int rootY() {
            return root / PixelMask.SIZE;
        }

        /** The piece's pixels with no metal: holes in the part. */
        public PixelMask missing() {
            return piece.andNot(metal);
        }

        /** Thinned pixels still there: darker on the part. */
        public PixelMask thinned() {
            return thin.and(metal);
        }

        /** The pixels the next blow could fill: inside the line, not cracked, beside the metal. */
        public PixelMask frontier() {
            PixelMask open = piece.andNot(metal).andNot(cracked);
            PixelMask edge = metal.grow(1);
            return open.and(edge);
        }

        public boolean started() {
            return blows > 0;
        }

        public boolean done() {
            return reserve <= 0 || frontier().isEmpty();
        }

        Work with(PixelMask metal, PixelMask thin, PixelMask burrs, PixelMask cracked, int reserve, int blows) {
            return new Work(piece, root, metal, thin, burrs, cracked, reserve, blows, minBlows);
        }
    }

    /** One blow's mark and the piece after it. */
    public record Blow(Mark mark, Work work) {
    }

    private DrawGrid() {
    }

    /** A blow on pixel (x, y) at heat {@code temp}. A finished piece takes no blow. */
    public static Blow blow(Work w, int x, int y, Temp temp) {
        if (w.done()) {
            return new Blow(Mark.MISSED, w);
        }
        int blows = w.blows() + (temp == Temp.WORK_HARDENING ? 2 : 1);
        Work struck = w.with(w.metal(), w.thin(), w.burrs(), w.cracked(), w.reserve(), blows);
        if (!PixelMask.inGrid(x, y)) {
            return new Blow(Mark.MISSED, struck);
        }
        boolean full = w.metal().has(x, y);
        if (temp == Temp.TOO_COLD || full && w.thin().has(x, y)) {
            return full ? new Blow(Mark.CRACKED, crack(struck, x, y)) : new Blow(Mark.MISSED, struck);
        }
        if (full) {
            return new Blow(Mark.THINNED, struck.with(w.metal(), w.thin().with(x, y), w.burrs(), w.cracked(),
                    w.reserve(), blows));
        }
        if (!w.piece().has(x, y)) {
            boolean over = w.metal().touches(x, y) && !w.burrs().has(x, y) && w.reserve() > 0;
            return over ? new Blow(Mark.BURRED, struck.with(w.metal(), w.thin(), w.burrs().with(x, y), w.cracked(),
                    w.reserve() - 1, blows)) : new Blow(Mark.MISSED, struck);
        }
        Work drawn = push(struck, x, y);
        return new Blow(drawn.metal().equals(w.metal()) ? Mark.MISSED : Mark.DREW, drawn);
    }

    /** True when a prospective blow cracks a cell or spends metal needed to complete the pattern. */
    public static boolean damagesOutline(Blow blow) {
        return blow.mark() == Mark.CRACKED || blow.mark() == Mark.BURRED
                && blow.work().reserve() < blow.work().missing().count();
    }

    /** Up to {@link #PUSH} pixels of the lump onto the edge of the metal nearest (x, y), one at a time. */
    private static Work push(Work w, int x, int y) {
        PixelMask metal = w.metal();
        int reserve = w.reserve();
        for (int n = 0; n < PUSH && reserve > 0; n++) {
            PixelMask edge = w.piece().andNot(metal).andNot(w.cracked()).and(metal.grow(1));
            int best = closest(edge, x, y);
            if (best < 0) {
                break;
            }
            metal = metal.with(best % PixelMask.SIZE, best / PixelMask.SIZE);
            reserve--;
        }
        return w.with(metal, w.thin(), w.burrs(), w.cracked(), reserve, w.blows());
    }

    private static Work crack(Work w, int x, int y) {
        return w.with(w.metal().without(x, y), w.thin().without(x, y), w.burrs(), w.cracked().with(x, y),
                w.reserve(), w.blows());
    }

    /** A blow that does all a blow can: the frontier pixel farthest along from the root; null when done. */
    public static int[] bestBlow(Work w) {
        if (w.done()) {
            return null;
        }
        PixelMask edge = w.frontier();
        int best = -1;
        int far = -1;
        for (int i = 0; i < PixelMask.SIZE * PixelMask.SIZE; i++) {
            int x = i % PixelMask.SIZE;
            int y = i / PixelMask.SIZE;
            int d = (x - w.rootX()) * (x - w.rootX()) + (y - w.rootY()) * (y - w.rootY());
            if (edge.has(x, y) && d > far) {
                far = d;
                best = i;
            }
        }
        return best < 0 ? null : new int[]{best % PixelMask.SIZE, best / PixelMask.SIZE};
    }

    /**
     * The grade of a finished piece: {@link ForgeQuality#grade} on its blows, capped by its marks.
     *
     * @param skillGrades Smithing's whole-grade bonus
     * @param cap         the anvil's cap
     * @param masterwork  whether Smithing 99's masterwork chance came up (only an unmarked piece takes it)
     */
    public static ForgeQuality grade(Work w, double skillGrades, ForgeQuality cap, boolean masterwork) {
        int missing = w.missing().count();
        boolean scuffed = !w.thinned().isEmpty() || !w.burrs().isEmpty();
        ForgeQuality marks = missing >= 2 ? ForgeQuality.ROUGH : missing == 1 ? ForgeQuality.PLAIN
                : scuffed ? ForgeQuality.FINE : ForgeQuality.MASTERWORK;
        boolean clean = marks == ForgeQuality.MASTERWORK;
        return ForgeQuality.min(ForgeQuality.grade(w.minBlows(), w.blows(), skillGrades, cap, masterwork && clean),
                marks);
    }

    /** The cell of {@code m} nearest (x, y), first in reading order on a tie; -1 when {@code m} is empty. */
    private static int closest(PixelMask m, int x, int y) {
        int best = -1;
        int near = Integer.MAX_VALUE;
        for (int i = 0; i < PixelMask.SIZE * PixelMask.SIZE; i++) {
            int cx = i % PixelMask.SIZE;
            int cy = i / PixelMask.SIZE;
            int d = (cx - x) * (cx - x) + (cy - y) * (cy - y);
            if (m.has(cx, cy) && d < near) {
                near = d;
                best = i;
            }
        }
        return best;
    }

    /** {@code before} plus the cells of {@code after} nearest the root, up to {@code size} in all. */
    private static PixelMask trim(PixelMask before, PixelMask after, int size, int root) {
        PixelMask out = before;
        PixelMask added = after.andNot(before);
        while (out.count() < size) {
            int c = closest(added, root % PixelMask.SIZE, root / PixelMask.SIZE);
            if (c < 0) {
                break;
            }
            out = out.with(c % PixelMask.SIZE, c / PixelMask.SIZE);
            added = added.without(c % PixelMask.SIZE, c / PixelMask.SIZE);
        }
        return out;
    }
}
