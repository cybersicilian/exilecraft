package com.cybersicilian.exile_core.ledger.client;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Bounded preview geometry. Each coarse cell keeps a sample for every actual layer it spans. */
final class BlueprintSlices {
    private static final int MAX_MODELS = 4096;
    private record Column(int x, int y, int z, int first, char[] symbols) {}
    record Cell(int x, int y, int z, int width, int height, int depth, char symbol) {}

    private final List<Column> columns = new ArrayList<>();
    private final int width, depth, stride;

    BlueprintSlices(List<List<String>> layers, Set<Character> materials) {
        width = layers.getFirst().getFirst().length();
        depth = layers.getFirst().size();
        var bins = new Int2ObjectOpenHashMap<char[]>();
        int step = 1;
        while (true) {
            bins.clear();
            int nx = Math.ceilDiv(width, step), nz = Math.ceilDiv(depth, step);
            scan: for (int y = 0; y < layers.size(); y++) {
                for (int z = 0; z < depth; z++) {
                    String row = layers.get(y).get(z);
                    int base = (y / step * nz + z / step) * nx;
                    for (int x = 0; x < row.length(); x++) {
                        char key = row.charAt(x);
                        if (key == ' ' || key == 0 || !materials.contains(key)) continue;
                        int index = base + x / step;
                        char[] samples = bins.get(index);
                        if (samples == null) {
                            samples = new char[step];
                            bins.put(index, samples);
                            if (bins.size() > MAX_MODELS) break scan;
                        }
                        samples[y % step] = key;
                    }
                }
            }
            if (bins.size() <= MAX_MODELS) break;
            step *= 2;
        }
        stride = step;
        int nx = Math.ceilDiv(width, step), nz = Math.ceilDiv(depth, step);
        for (var entry : bins.int2ObjectEntrySet()) {
            int n = entry.getIntKey(), first = 0;
            char[] symbols = entry.getValue();
            while (symbols[first] == 0) first++;
            columns.add(new Column(n % nx * step, n / nx / nz * step, n / nx % nz * step, first, symbols));
        }
    }

    boolean simplified() { return stride > 1; }

    /** Cut at an exclusive Y coordinate, never borrowing a block from above the cut. */
    List<Cell> below(int ceiling) {
        List<Cell> visible = new ArrayList<>(columns.size());
        for (Column column : columns) {
            int last = Math.min(stride, ceiling - column.y) - 1;
            while (last >= column.first && column.symbols[last] == 0) last--;
            if (last < column.first) continue;
            visible.add(new Cell(column.x, column.y + column.first, column.z, Math.min(stride, width - column.x),
                    last - column.first + 1, Math.min(stride, depth - column.z), column.symbols[last]));
        }
        return visible;
    }
}
