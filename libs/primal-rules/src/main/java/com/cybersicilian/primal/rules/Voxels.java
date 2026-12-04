package com.cybersicilian.primal.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A shape of voxels: 1 to {@value #MAX_LAYERS} layers of a {@link Grid}, bottom layer first. A voxel is an eighth of
 * a block on each side. A knapping head is one layer; a clay pot, a carved bowl or a stone quern several.
 */
public final class Voxels {
    public static final int MAX_LAYERS = 8;

    private final long[] layers;

    public Voxels(long[] layers) {
        if (layers.length == 0 || layers.length > MAX_LAYERS) {
            throw new IllegalArgumentException("1.." + MAX_LAYERS + " layers, got " + layers.length);
        }
        this.layers = layers.clone();
    }

    /** One layer. */
    public static Voxels flat(long layer) {
        return new Voxels(new long[]{layer});
    }

    /** {@code height} full layers: an uncut block, or a full knapping stone at height 1. */
    public static Voxels full(int height) {
        long[] l = new long[height];
        Arrays.fill(l, Grid.FULL);
        return new Voxels(l);
    }

    /** One layer of rows ({@link Grid#parse}). */
    public static Voxels parseFlat(List<String> rows) {
        return flat(Grid.parse(rows));
    }

    /** Layers of rows, bottom layer first; each layer as {@link Grid#parse}. */
    public static Voxels parse(List<List<String>> layers) {
        if (layers.isEmpty() || layers.size() > MAX_LAYERS) {
            throw new IllegalArgumentException("1.." + MAX_LAYERS + " layers, got " + layers.size());
        }
        long[] out = new long[layers.size()];
        for (int y = 0; y < layers.size(); y++) {
            out[y] = Grid.parse(layers.get(y));
        }
        return new Voxels(out);
    }

    public int height() {
        return layers.length;
    }

    /** The layer's cells, or 0 above the shape. */
    public long layer(int y) {
        return y >= 0 && y < layers.length ? layers[y] : 0L;
    }

    public long[] layers() {
        return layers.clone();
    }

    public boolean get(int x, int y, int z) {
        return Grid.has(layer(y), x, z);
    }

    public int voxels() {
        int n = 0;
        for (long l : layers) {
            n += Long.bitCount(l);
        }
        return n;
    }

    /** The index of the column's top voxel, or -1 for an empty column. */
    public int top(int x, int z) {
        return top(layers, x, z);
    }

    static int top(long[] layers, int x, int z) {
        long b = Grid.bit(x, z);
        for (int y = layers.length - 1; y >= 0; y--) {
            if ((layers[y] & b) != 0) {
                return y;
            }
        }
        return -1;
    }

    /**
     * Whether every column is solid from the bottom up with no gaps: the only shapes that can be carved from above,
     * since a tool takes the top voxel of a column.
     */
    public boolean heightmap() {
        for (int z = 0; z < Grid.SIZE; z++) {
            for (int x = 0; x < Grid.SIZE; x++) {
                int t = top(x, z);
                for (int y = 0; y < t; y++) {
                    if (!get(x, y, z)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** The layers as rows again (for messages and tests). */
    public List<List<String>> rows() {
        List<List<String>> out = new ArrayList<>();
        for (long l : layers) {
            out.add(Grid.rows(l));
        }
        return out;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Voxels v && Arrays.equals(layers, v.layers);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(layers);
    }

    @Override
    public String toString() {
        return "Voxels" + rows();
    }
}
