package com.cybersicilian.exile_core.client.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/** Partition a 16-pixel square into disjoint rectangles. Side numbers run clockwise from north.
 * Only the geometry is shared across models and reloads. No world, sprite or block references. */
final class TileEdges {
    static final int CENTER = 4;
    record Patch(int side, int x0, int z0, int x1, int z1) {}

    // Tufts and gaps in runs, up to three pixels deep. Offset and reflect them along each seam.
    private static final int[] DEPTH = {1, 1, 2, 2, 3, 2, 2, 1, 0, 0, 1, 1, 1, 2, 2, 0};
    private static final ConcurrentHashMap<Integer, List<Patch>> SHAPES = new ConcurrentHashMap<>();

    private TileEdges() {}

    static List<Patch> shape(int mask, long seed) {
        int key = (mask & 15) | ((int) (seed ^ (seed >>> 32)) & 31) << 4;
        return SHAPES.computeIfAbsent(key, TileEdges::partition);
    }

    private static List<Patch> partition(int key) {
        int[] cells = new int[256];
        for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++)
                cells[z * 16 + x] = owner(key, x, z);

        var result = new ArrayList<Patch>();
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int side = cells[z * 16 + x];
                if (side < 0) continue;
                int end = x + 1;
                while (end < 16 && cells[z * 16 + end] == side) end++;
                int bottom = z;
                rows: while (bottom < 16) {
                    for (int i = x; i < end; i++)
                        if (cells[bottom * 16 + i] != side) break rows;
                    java.util.Arrays.fill(cells, bottom * 16 + x, bottom * 16 + end, -1);
                    bottom++;
                }
                result.add(new Patch(side, x, z, end, bottom));
            }
        }
        return List.copyOf(result);
    }

    private static int owner(int key, int x, int z) {
        int side = CENTER, nearest = 3;
        for (int i = 0; i < 4; i++) {
            int along = (key & 256) == 0 ? x : 15 - x;
            if ((key & (1 << i)) != 0 && z < nearest && z < DEPTH[(along + (key >> 4) + i * 5) & 15]) {
                side = i;
                nearest = z;
            }
            int oldX = x;
            x = z;
            z = 15 - oldX;
        }
        return side;
    }
}
