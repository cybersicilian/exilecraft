package com.cybersicilian.exile.rules.knapping;

import java.util.Arrays;
import java.util.List;

/**
 * A 16x16 grid of on/off cells, one per pixel of a Minecraft item sprite: bit {@code y * 16 + x} is column x, row y,
 * top-left first, held in four longs. Immutable. Carving ({@link CarveGrid}) works on these, so a cell cut on the bench
 * is the same pixel on the finished item.
 */
public final class PixelMask {
    /** Cells per side. */
    public static final int SIZE = 16;
    private static final int WORDS = SIZE * SIZE / 64;
    public static final PixelMask EMPTY = new PixelMask(new long[WORDS]);
    public static final PixelMask FULL;

    static {
        long[] all = new long[WORDS];
        Arrays.fill(all, -1L);
        FULL = new PixelMask(all);
    }

    private final long[] words;

    private PixelMask(long[] words) {
        this.words = words;
    }

    /** From the four longs of {@link #words()}; anything other than four is refused. */
    public static PixelMask of(List<Long> words) {
        if (words.size() != WORDS) {
            throw new IllegalArgumentException("a pixel mask is " + WORDS + " longs, got " + words.size());
        }
        long[] w = new long[WORDS];
        for (int i = 0; i < WORDS; i++) {
            w[i] = words.get(i);
        }
        return new PixelMask(w);
    }

    /** The four longs that hold the mask, for codecs. */
    public List<Long> words() {
        return List.of(words[0], words[1], words[2], words[3]);
    }

    public static boolean inGrid(int x, int y) {
        return x >= 0 && x < SIZE && y >= 0 && y < SIZE;
    }

    /** A hit on a sprite, including the offset from the centre of its cell in cell widths. */
    public record Hit(int x, int y, double dx, double dy) {
        /** Stay on target, or catch the nearest marked edge within the worker's tolerance. */
        public Hit near(PixelMask targets, double tolerance) {
            if (targets.has(x, y) || tolerance <= 0) return this;
            double margin = Math.min(tolerance, 0.49);
            int nx = x + (dx > 0 ? 1 : -1);
            int ny = y + (dy > 0 ? 1 : -1);
            boolean horizontal = 0.5 - Math.abs(dx) <= margin && targets.has(nx, y);
            boolean vertical = 0.5 - Math.abs(dy) <= margin && targets.has(x, ny);
            if (horizontal && (!vertical || Math.abs(dx) >= Math.abs(dy))) return new Hit(nx, y, 0, 0);
            if (vertical) return new Hit(x, ny, 0, 0);
            return this;
        }
    }

    public boolean has(int x, int y) {
        if (!inGrid(x, y)) {
            return false;
        }
        int i = y * SIZE + x;
        return (words[i >>> 6] & (1L << (i & 63))) != 0;
    }

    public PixelMask with(int x, int y) {
        return set(x, y, true);
    }

    public PixelMask without(int x, int y) {
        return set(x, y, false);
    }

    private PixelMask set(int x, int y, boolean on) {
        if (!inGrid(x, y) || has(x, y) == on) {
            return this;
        }
        long[] w = words.clone();
        int i = y * SIZE + x;
        w[i >>> 6] ^= 1L << (i & 63);
        return new PixelMask(w);
    }

    public PixelMask and(PixelMask o) {
        long[] w = new long[WORDS];
        for (int i = 0; i < WORDS; i++) {
            w[i] = words[i] & o.words[i];
        }
        return new PixelMask(w);
    }

    public PixelMask or(PixelMask o) {
        long[] w = new long[WORDS];
        for (int i = 0; i < WORDS; i++) {
            w[i] = words[i] | o.words[i];
        }
        return new PixelMask(w);
    }

    /** The cells of this mask that {@code o} does not have. */
    public PixelMask andNot(PixelMask o) {
        long[] w = new long[WORDS];
        for (int i = 0; i < WORDS; i++) {
            w[i] = words[i] & ~o.words[i];
        }
        return new PixelMask(w);
    }

    public int count() {
        int n = 0;
        for (long w : words) {
            n += Long.bitCount(w);
        }
        return n;
    }

    public boolean isEmpty() {
        return count() == 0;
    }

    /** The mask grown by {@code steps} cells in all eight directions, clipped to the grid. */
    public PixelMask grow(int steps) {
        PixelMask m = this;
        for (int s = 0; s < steps; s++) {
            PixelMask next = m;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    if (!m.has(x, y) && m.touches(x, y)) {
                        next = next.with(x, y);
                    }
                }
            }
            m = next;
        }
        return m;
    }

    /** Whether any of the eight cells round (x, y) is set. */
    public boolean touches(int x, int y) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if ((dx != 0 || dy != 0) && has(x + dx, y + dy)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Reads up to 16 rows of up to 16 characters, top row first: {@code #} or {@code X} set, {@code .}, {@code _} or
     * a space clear; short and missing rows are clear.
     */
    public static PixelMask parse(List<String> rows) {
        if (rows.size() > SIZE) {
            throw new IllegalArgumentException("a pixel mask has at most " + SIZE + " rows, got " + rows.size());
        }
        PixelMask m = EMPTY;
        for (int y = 0; y < rows.size(); y++) {
            String row = rows.get(y);
            if (row.length() > SIZE) {
                throw new IllegalArgumentException("row " + y + " is longer than " + SIZE + ": '" + row + "'");
            }
            for (int x = 0; x < row.length(); x++) {
                switch (row.charAt(x)) {
                    case '#', 'X' -> m = m.with(x, y);
                    case '.', '_', ' ' -> {
                    }
                    default -> throw new IllegalArgumentException("bad character '" + row.charAt(x) + "' in row " + y);
                }
            }
        }
        return m;
    }

    /** Rows of {@code #} and {@code .}, for logs and tests. */
    public String render() {
        StringBuilder out = new StringBuilder();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                out.append(has(x, y) ? '#' : '.');
            }
            if (y < SIZE - 1) {
                out.append('\n');
            }
        }
        return out.toString();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PixelMask m && Arrays.equals(words, m.words);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(words);
    }

    @Override
    public String toString() {
        return render();
    }
}
