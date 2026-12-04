package com.cybersicilian.primal.rules;

import java.util.List;

/**
 * Carving: work that only takes material away. Knapping (one layer of chips struck off a laid stone), whittling (a
 * knife taking shavings off a block of wood) and stone carving (a chisel taking chips off a block of stone) all run
 * this rule; they differ only in their data.
 *
 * <p>The work is a stack of layers ({@code long[]}, bottom first), full when laid. Each stroke takes the top voxel of
 * the column it lands on. A pattern is a {@link Voxels} heightmap: what the finished piece keeps. Take a voxel the
 * pattern keeps and the piece is spoiled; when what is left is exactly the pattern, the piece is done.
 */
public final class Carve {
    /** What a stroke did. */
    public enum Outcome {
        /** Nothing left in that column (or outside the grid). */
        EMPTY,
        /** A voxel came off and the piece is still on its way. */
        CARVED,
        /** A voxel the pattern keeps came off: the piece is spoiled. */
        RUINED,
        /** The last voxel outside the pattern came off: the piece is finished. */
        DONE
    }

    /** The outcome, the work after it, and the layer the voxel came off (-1 for {@link Outcome#EMPTY}). */
    public record Stroke(Outcome outcome, long[] work, int y) {
    }

    private Carve() {
    }

    /** A freshly laid piece: {@code height} full layers. */
    public static long[] full(int height) {
        return Voxels.full(height).layers();
    }

    /** Whether the pattern can still be reached: every voxel it keeps is still there, and it is no taller. */
    public static boolean fits(long[] work, Voxels pattern) {
        if (pattern.height() > work.length) {
            return false;
        }
        for (int y = 0; y < pattern.height(); y++) {
            if ((pattern.layer(y) & ~work[y]) != 0) {
                return false;
            }
        }
        return true;
    }

    /** Whether what is left is exactly the pattern. */
    public static boolean done(long[] work, Voxels pattern) {
        for (int y = 0; y < Math.max(work.length, pattern.height()); y++) {
            long w = y < work.length ? work[y] : 0L;
            if (w != pattern.layer(y)) {
                return false;
            }
        }
        return true;
    }

    /** Voxels still to take off before the pattern is reached (0 when done or when it no longer fits). */
    public static int left(long[] work, Voxels pattern) {
        if (!fits(work, pattern)) {
            return 0;
        }
        int n = 0;
        for (int y = 0; y < work.length; y++) {
            n += Long.bitCount(work[y] & ~pattern.layer(y));
        }
        return n;
    }

    /** Voxels outside the pattern on the column's top: what the ghost marks as still to take. */
    public static long excess(long[] work, Voxels pattern, int y) {
        return y >= 0 && y < work.length ? work[y] & ~pattern.layer(y) : 0L;
    }

    /** The column's top voxel layer, or -1. */
    public static int top(long[] work, int x, int z) {
        return Voxels.top(work, x, z);
    }

    /** Takes the top voxel of column (x, z), judged against the pattern being worked. */
    public static Stroke strike(long[] work, Voxels pattern, int x, int z) {
        int y = top(work, x, z);
        if (y < 0) {
            return new Stroke(Outcome.EMPTY, work.clone(), -1);
        }
        long[] after = work.clone();
        after[y] &= ~Grid.bit(x, z);
        if (pattern.get(x, y, z)) {
            return new Stroke(Outcome.RUINED, after, y);
        }
        return new Stroke(done(after, pattern) ? Outcome.DONE : Outcome.CARVED, after, y);
    }

    /**
     * The pattern a first stroke at (x, z) picks when none is chosen yet: the first, in list order, that still fits
     * and does not keep the column's top voxel. -1 when every fitting pattern keeps it.
     */
    public static int choose(long[] work, List<Voxels> patterns, int x, int z) {
        int y = top(work, x, z);
        if (y < 0) {
            return -1;
        }
        for (int i = 0; i < patterns.size(); i++) {
            Voxels p = patterns.get(i);
            if (fits(work, p) && !p.get(x, y, z)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The next pattern after {@code current} (in list order, wrapping round) that still fits; -1 when none does. With
     * {@code current} -1, the first that fits.
     */
    public static int next(long[] work, List<Voxels> patterns, int current) {
        int n = patterns.size();
        for (int step = 1; step <= n; step++) {
            int i = current < 0 ? step - 1 : Math.floorMod(current + step, n);
            if (fits(work, patterns.get(i))) {
                return i;
            }
        }
        return -1;
    }

    /** Whether nothing has been taken yet (so breaking it gives the material back). */
    public static boolean untouched(long[] work) {
        for (long l : work) {
            if (l != Grid.FULL) {
                return false;
            }
        }
        return true;
    }
}
