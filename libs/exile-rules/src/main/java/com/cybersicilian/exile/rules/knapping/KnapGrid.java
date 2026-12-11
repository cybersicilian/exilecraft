package com.cybersicilian.exile.rules.knapping;

import java.util.List;

/**
 * Knapping's fit rule: an 8x8 grid of chips on a knapping surface, held as one {@code long} (bit {@code y * 8 + x}
 * set while the chip at column x, row y is still there). A pattern is the same kind of mask: the chips the finished
 * piece keeps. Each strike knocks one chip off. Knock off one the pattern keeps and the piece is nicked, not ruined:
 * knapping forgives as whittling does (Ian, 2026-12-04), so the stone breaks only at the {@link #BREAK_AT}th nick, as
 * a whittled piece splits at {@link CarveGrid#SPLIT_AT}, and a finished piece is graded by its nicks the same way
 * ({@link CarveGrid#grade}). When no chip outside the pattern is left, the piece is done.
 *
 * <p>Pure Java (no Minecraft), so it is tested here; Exile Tinkers' knapping surface block entity runs it.
 */
public final class KnapGrid {
    /** Chips per side. */
    public static final int SIZE = 8;
    /** A fresh surface: every chip there. */
    public static final long FULL = -1L;
    /** Nicks that break the stone: whittling's {@link CarveGrid#SPLIT_AT}, so the two forgive alike. */
    public static final int BREAK_AT = CarveGrid.SPLIT_AT;

    /** What a strike did. */
    public enum Outcome {
        /** Nothing there to knock off (or outside the grid). */
        EMPTY,
        /** A chip came off (perhaps one the pattern keeps: a nick) and the piece is still on its way. */
        CHIPPED,
        /** The chip that came off was a nick too many: the piece is spoiled. */
        RUINED,
        /** The last chip outside the pattern came off: the piece is finished. */
        DONE
    }

    /** The outcome of a strike and the chips left after it. */
    public record Strike(Outcome outcome, long chips) {
    }

    private KnapGrid() {
    }

    public static boolean inGrid(int x, int y) {
        return x >= 0 && x < SIZE && y >= 0 && y < SIZE;
    }

    public static long bit(int x, int y) {
        if (!inGrid(x, y)) {
            throw new IllegalArgumentException("cell outside the grid: " + x + "," + y);
        }
        return 1L << (y * SIZE + x);
    }

    public static boolean has(long chips, int x, int y) {
        return inGrid(x, y) && (chips & bit(x, y)) != 0;
    }

    public static long remove(long chips, int x, int y) {
        return inGrid(x, y) ? chips & ~bit(x, y) : chips;
    }

    /** The chips the pattern keeps that have been knocked off. */
    public static int nicks(long chips, long pattern) {
        return Long.bitCount(pattern & ~chips);
    }

    /** Whether the pattern can still be made: fewer than {@link #BREAK_AT} of its chips are knocked off. */
    public static boolean fits(long chips, long pattern) {
        return nicks(chips, pattern) < BREAK_AT;
    }

    /**
     * Whether the stone shows its crack: one nick short of {@link #BREAK_AT}, so the next chip the pattern keeps breaks
     * it. The build-up a player can see before the break (#2677): the surface draws a crack and the strike that opens it
     * sounds deeper.
     */
    public static boolean cracked(long chips, long pattern) {
        return pattern != 0 && nicks(chips, pattern) == BREAK_AT - 1;
    }

    /** Whether no chip outside the pattern is left (the piece may be nicked). */
    public static boolean done(long chips, long pattern) {
        return (chips & ~pattern) == 0;
    }

    /** Chips still to knock off before the pattern is reached (0 when done or when it can no longer fit). */
    public static int left(long chips, long pattern) {
        return fits(chips, pattern) ? Long.bitCount(chips & ~pattern) : 0;
    }

    /** Knocks the chip at (x, y) off, judged against the pattern being worked. */
    public static Strike strike(long chips, long pattern, int x, int y) {
        if (!has(chips, x, y)) {
            return new Strike(Outcome.EMPTY, chips);
        }
        long after = remove(chips, x, y);
        if (nicks(after, pattern) >= BREAK_AT) {
            return new Strike(Outcome.RUINED, after);
        }
        return new Strike(done(after, pattern) ? Outcome.DONE : Outcome.CHIPPED, after);
    }

    /**
     * The pattern a first strike at (x, y) picks when none is chosen yet: the first, in list order, that still fits
     * and does not keep that chip. -1 when every fitting pattern keeps it.
     */
    public static int choose(long chips, List<Long> patterns, int x, int y) {
        if (!has(chips, x, y)) {
            return -1;
        }
        for (int i = 0; i < patterns.size(); i++) {
            long p = patterns.get(i);
            if (fits(chips, p) && (p & bit(x, y)) == 0) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The next pattern after {@code current} (in list order, wrapping round) that still fits the chips; -1 when none
     * does. With {@code current} -1, the first that fits.
     */
    public static int next(long chips, List<Long> patterns, int current) {
        int n = patterns.size();
        for (int step = 1; step <= n; step++) {
            int i = Math.floorMod(current + step, n);
            if (current < 0) {
                i = step - 1;
            }
            if (fits(chips, patterns.get(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Reads a pattern from up to 8 rows of up to 8 characters, top row first: {@code #} or {@code X} for a chip the
     * piece keeps, {@code .}, {@code _} or a space for one knocked off. Short rows and missing rows are knocked off.
     *
     * @throws IllegalArgumentException for a bad character, too many rows or columns, or a pattern that keeps
     *                                  nothing or everything
     */
    public static long parse(List<String> rows) {
        if (rows.size() > SIZE) {
            throw new IllegalArgumentException("a pattern has at most " + SIZE + " rows, got " + rows.size());
        }
        long mask = 0;
        for (int y = 0; y < rows.size(); y++) {
            String row = rows.get(y);
            if (row.length() > SIZE) {
                throw new IllegalArgumentException("row " + y + " is longer than " + SIZE + ": '" + row + "'");
            }
            for (int x = 0; x < row.length(); x++) {
                char c = row.charAt(x);
                switch (c) {
                    case '#', 'X' -> mask |= bit(x, y);
                    case '.', '_', ' ' -> {
                    }
                    default -> throw new IllegalArgumentException("bad character '" + c + "' in row " + y);
                }
            }
        }
        if (mask == 0) {
            throw new IllegalArgumentException("the pattern keeps no chips");
        }
        if (mask == FULL) {
            throw new IllegalArgumentException("the pattern knocks off no chips");
        }
        return mask;
    }

    /** The mask as rows of {@code #} and {@code .}, for logs and tests. */
    public static String render(long mask) {
        StringBuilder out = new StringBuilder();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                out.append(has(mask, x, y) ? '#' : '.');
            }
            if (y < SIZE - 1) {
                out.append('\n');
            }
        }
        return out.toString();
    }
}
