package com.cybersicilian.exile.rules.pottery;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A clay forming target: up to {@link #MAX_LAYERS} layers of an {@value #SIZE}x{@value #SIZE} grid, bottom layer
 * first. Each layer is a 64-bit mask, bit {@code z * SIZE + x}. Patterns are written as rows of text, one string per
 * row (north to south), {@code '#'} for clay and anything else for empty.
 */
public final class ClayPattern {
    public static final int SIZE = 8;
    public static final int MAX_LAYERS = 8;

    private final long[] layers;

    public ClayPattern(long[] layers) {
        if (layers.length == 0 || layers.length > MAX_LAYERS) throw new IllegalArgumentException("1.." + MAX_LAYERS + " layers");
        this.layers = layers.clone();
    }

    /** Parses layers of rows; short rows and missing rows are empty. */
    public static ClayPattern parse(List<List<String>> rows) {
        if (rows.isEmpty() || rows.size() > MAX_LAYERS) throw new IllegalArgumentException("1.." + MAX_LAYERS + " layers");
        long[] out = new long[rows.size()];
        for (int y = 0; y < rows.size(); y++) {
            List<String> layer = rows.get(y);
            if (layer.size() > SIZE) throw new IllegalArgumentException("layer " + y + " has more than " + SIZE + " rows");
            for (int z = 0; z < layer.size(); z++) {
                String row = layer.get(z);
                if (row.length() > SIZE) throw new IllegalArgumentException("layer " + y + " row " + z + " is wider than " + SIZE);
                for (int x = 0; x < row.length(); x++) if (row.charAt(x) == '#') out[y] |= bit(x, z);
            }
        }
        return new ClayPattern(out);
    }

    public static long bit(int x, int z) { return 1L << (z * SIZE + x); }

    public static boolean inGrid(int x, int z) { return x >= 0 && z >= 0 && x < SIZE && z < SIZE; }

    public int height() { return layers.length; }

    /** The layer's mask, or 0 above the pattern. */
    public long layer(int y) { return y >= 0 && y < layers.length ? layers[y] : 0L; }

    public long[] layers() { return layers.clone(); }

    public boolean get(int x, int y, int z) { return inGrid(x, z) && (layer(y) & bit(x, z)) != 0; }

    /** Clay voxels in the whole piece. */
    public int voxels() {
        int n = 0;
        for (long l : layers) n += Long.bitCount(l);
        return n;
    }

    /** Clay balls the piece takes at {@code perBall} voxels a ball, rounded up. */
    public int balls(int perBall) { return (voxels() + perBall - 1) / perBall; }

    /** The pattern as text rows again (for messages and tests). */
    public List<List<String>> rows() {
        List<List<String>> out = new ArrayList<>();
        for (long l : layers) {
            List<String> layer = new ArrayList<>();
            for (int z = 0; z < SIZE; z++) {
                StringBuilder sb = new StringBuilder();
                for (int x = 0; x < SIZE; x++) sb.append((l & bit(x, z)) != 0 ? '#' : '.');
                layer.add(sb.toString());
            }
            out.add(layer);
        }
        return out;
    }

    @Override
    public boolean equals(Object o) { return o instanceof ClayPattern p && Arrays.equals(layers, p.layers); }

    @Override
    public int hashCode() { return Arrays.hashCode(layers); }
}
