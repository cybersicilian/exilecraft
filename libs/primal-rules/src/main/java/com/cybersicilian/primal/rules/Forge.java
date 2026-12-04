package com.cybersicilian.primal.rules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Forging on an anvil: hot metal is moved, not removed. The workpiece is one layer of the {@link Grid}, seen from
 * above. Every item of stock laid on it (an ingot) adds its voxels in a lump round the middle. Three strokes:
 * <ul>
 *   <li><b>draw</b> (a hammer): the struck voxel moves one cell away from the smith, if that cell is free;</li>
 *   <li><b>upset</b> (a hammer, sneaking): the struck voxel moves one cell toward the smith, if that cell is free;</li>
 *   <li><b>cut</b> (a chisel): the struck voxel is cut off, lost as scale.</li>
 * </ul>
 * The piece is done when its voxels are exactly the pattern. Metal moves only while hot. A metal that can be worked
 * cold (copper, gold) may also be hammered cold, but each cold stroke strains it; at its strain limit it is too hard
 * to move until it is annealed (heated again), which clears the strain.
 *
 * <p>Every wasted stroke counts as a mistake: a push against something, a cut into the pattern, a stroke on metal too
 * cold or too strained to move. Mistakes, not stroke count, decide the {@link Quality}.
 */
public final class Forge {
    /** What a stroke did. */
    public enum Outcome {
        /** A voxel moved. */
        MOVED,
        /** A voxel was cut off. */
        CUT,
        /** Nothing at that cell: a miss, not counted. */
        EMPTY,
        /** The cell it would move to is taken or off the anvil. */
        BLOCKED,
        /** The metal is too cold to move. */
        TOO_COLD,
        /** Cold-worked to its limit: it must be annealed. */
        STRAINED,
        /** The piece now matches the pattern. */
        DONE
    }

    public enum Stroke { DRAW, UPSET, CUT }

    /**
     * The workpiece: its voxels, the strokes and mistakes so far, and the cold strain since it was last hot.
     */
    public record Work(long cells, int strokes, int mistakes, int strain) {
        public static final Work EMPTY = new Work(0L, 0, 0, 0);

        public int voxels() {
            return Long.bitCount(cells);
        }

        public Work annealed() {
            return new Work(cells, strokes, mistakes, 0);
        }
    }

    /** The outcome, the work after it, and where the struck voxel went (-1, -1 when it didn't move). */
    public record Result(Outcome outcome, Work work, int toX, int toZ) {
    }

    /** The order stock fills the anvil: nearest the middle first, then north to south, west to east. */
    private static final int[] FILL_ORDER;

    static {
        List<Integer> cells = new ArrayList<>();
        for (int i = 0; i < Grid.SIZE * Grid.SIZE; i++) {
            cells.add(i);
        }
        double c = (Grid.SIZE - 1) / 2.0;
        cells.sort(Comparator.<Integer>comparingDouble(i -> {
            double dx = i % Grid.SIZE - c;
            double dz = i / Grid.SIZE - c;
            // Squarish lumps (Chebyshev first, then round off the corners), so an ingot lies as a 4x4 block.
            return Math.max(Math.abs(dx), Math.abs(dz)) * 10 + Math.hypot(dx, dz);
        }).thenComparingInt(i -> i));
        FILL_ORDER = cells.stream().mapToInt(Integer::intValue).toArray();
    }

    private Forge() {
    }

    /** Lays {@code voxels} more metal on the work, filling free cells from the middle out. */
    public static Work add(Work work, int voxels) {
        long cells = work.cells();
        int left = voxels;
        for (int i : FILL_ORDER) {
            if (left <= 0) {
                break;
            }
            long b = 1L << i;
            if ((cells & b) == 0) {
                cells |= b;
                left--;
            }
        }
        return new Work(cells, work.strokes(), work.mistakes(), work.strain());
    }

    /** Whether more stock fits: the anvil holds one grid of metal. */
    public static boolean room(Work work, int voxels) {
        return work.voxels() + voxels <= Grid.SIZE * Grid.SIZE;
    }

    /**
     * One stroke at cell (x, z).
     *
     * @param dx        the smith's facing across the anvil, x step (-1, 0 or 1; draw moves this way, upset the other)
     * @param dz        the same, z step
     * @param hot       whether the metal is at working heat
     * @param coldLimit cold strokes the metal takes before it must be annealed; 0 for a metal that can't be worked cold
     */
    public static Result strike(Work work, long pattern, int x, int z, Stroke stroke, int dx, int dz, boolean hot,
                                int coldLimit) {
        long cells = work.cells();
        if (!Grid.has(cells, x, z)) {
            return new Result(Outcome.EMPTY, work, -1, -1);
        }
        int strokes = work.strokes() + 1;
        if (stroke == Stroke.CUT) {
            long after = Grid.clear(cells, x, z);
            boolean mistake = Grid.has(pattern, x, z);
            Work w = new Work(after, strokes, work.mistakes() + (mistake ? 1 : 0), work.strain());
            return new Result(after == pattern ? Outcome.DONE : Outcome.CUT, w, -1, -1);
        }
        int strain = work.strain();
        if (!hot) {
            if (coldLimit <= 0) {
                return new Result(Outcome.TOO_COLD, new Work(cells, strokes, work.mistakes() + 1, strain), -1, -1);
            }
            if (strain >= coldLimit) {
                return new Result(Outcome.STRAINED, new Work(cells, strokes, work.mistakes() + 1, strain), -1, -1);
            }
            strain++;
        }
        int sx = stroke == Stroke.DRAW ? dx : -dx;
        int sz = stroke == Stroke.DRAW ? dz : -dz;
        int tx = x + sx;
        int tz = z + sz;
        if ((sx == 0 && sz == 0) || !Grid.inGrid(tx, tz) || Grid.has(cells, tx, tz)) {
            return new Result(Outcome.BLOCKED, new Work(cells, strokes, work.mistakes() + 1, strain), -1, -1);
        }
        long after = Grid.set(Grid.clear(cells, x, z), tx, tz);
        Work w = new Work(after, strokes, work.mistakes(), strain);
        return new Result(after == pattern ? Outcome.DONE : Outcome.MOVED, w, tx, tz);
    }

    /** Cells the pattern wants that are still empty: the ghost outline. */
    public static long missing(Work work, long pattern) {
        return pattern & ~work.cells();
    }

    /** Metal outside the pattern: to move in or cut off. */
    public static long extra(Work work, long pattern) {
        return work.cells() & ~pattern;
    }

    /** Whether the pattern can be reached with the metal there is (cutting only takes away). */
    public static boolean enough(Work work, long pattern) {
        return work.voxels() >= Long.bitCount(pattern);
    }

    /**
     * The pattern a first stroke picks when none is chosen: the first, in list order, the metal is enough for. -1
     * when there is too little metal for all of them.
     */
    public static int choose(Work work, List<Long> patterns) {
        for (int i = 0; i < patterns.size(); i++) {
            if (enough(work, patterns.get(i))) {
                return i;
            }
        }
        return -1;
    }

    /** The next pattern after {@code current} (wrapping round) the metal is enough for; -1 when none. */
    public static int next(Work work, List<Long> patterns, int current) {
        int n = patterns.size();
        for (int step = 1; step <= n; step++) {
            int i = current < 0 ? step - 1 : Math.floorMod(current + step, n);
            if (enough(work, patterns.get(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The smith's facing across the anvil from where they stand: the dominant horizontal axis of the vector from the
     * smith to the anvil's centre. Returns {dx, dz}.
     */
    public static int[] facing(double fromX, double fromZ, double anvilX, double anvilZ) {
        double vx = anvilX - fromX;
        double vz = anvilZ - fromZ;
        if (Math.abs(vx) >= Math.abs(vz)) {
            return new int[]{vx >= 0 ? 1 : -1, 0};
        }
        return new int[]{0, vz >= 0 ? 1 : -1};
    }
}
