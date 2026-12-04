package com.cybersicilian.primal.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * The square every hands-on process works on: {@value #SIZE} by {@value #SIZE} cells held in one {@code long}, bit
 * {@code z * SIZE + x} for column x, row z (row 0 is north, the top row as written). Knapping chips, clay and carved
 * voxels in a layer, and metal on the anvil all use it.
 */
public final class Grid {
    /** Cells per side. */
    public static final int SIZE = 8;
    /** Every cell set. */
    public static final long FULL = -1L;

    private Grid() {
    }

    public static boolean inGrid(int x, int z) {
        return x >= 0 && x < SIZE && z >= 0 && z < SIZE;
    }

    /** The cell's bit; 0 outside the grid. */
    public static long bit(int x, int z) {
        return inGrid(x, z) ? 1L << (z * SIZE + x) : 0L;
    }

    public static boolean has(long cells, int x, int z) {
        return (cells & bit(x, z)) != 0;
    }

    public static long set(long cells, int x, int z) {
        return cells | bit(x, z);
    }

    public static long clear(long cells, int x, int z) {
        return cells & ~bit(x, z);
    }

    public static int count(long cells) {
        return Long.bitCount(cells);
    }

    /**
     * Reads up to 8 rows of up to 8 characters, top row first: {@code #} or {@code X} for a set cell, {@code .},
     * {@code _} or a space for an empty one. Short and missing rows are empty.
     *
     * @throws IllegalArgumentException for a bad character or too many rows or columns
     */
    public static long parse(List<String> rows) {
        if (rows.size() > SIZE) {
            throw new IllegalArgumentException("at most " + SIZE + " rows, got " + rows.size());
        }
        long mask = 0;
        for (int z = 0; z < rows.size(); z++) {
            String row = rows.get(z);
            if (row.length() > SIZE) {
                throw new IllegalArgumentException("row " + z + " is longer than " + SIZE + ": '" + row + "'");
            }
            for (int x = 0; x < row.length(); x++) {
                char c = row.charAt(x);
                switch (c) {
                    case '#', 'X' -> mask |= bit(x, z);
                    case '.', '_', ' ' -> {
                    }
                    default -> throw new IllegalArgumentException("bad character '" + c + "' in row " + z);
                }
            }
        }
        return mask;
    }

    /** The cells as 8 rows of {@code #} and {@code .}, top row first. */
    public static List<String> rows(long cells) {
        List<String> out = new ArrayList<>(SIZE);
        for (int z = 0; z < SIZE; z++) {
            StringBuilder sb = new StringBuilder(SIZE);
            for (int x = 0; x < SIZE; x++) {
                sb.append(has(cells, x, z) ? '#' : '.');
            }
            out.add(sb.toString());
        }
        return out;
    }
}
