package com.cybersicilian.exile_core.world.gen;

/** One rigid floor per house. On a 32-square plan, paired houses face a six-wide street.
 * Height changes belong in the gaps between the eaves. Coordinates are before rotation. */
final class TerraceGrid {
    private final int width, depth;
    final int[] floors;

    TerraceGrid(int xSize, int zSize, int[] floors) {
        width = xSize / 16;
        depth = zSize / 16;
        if (width * depth != floors.length || xSize % 32 != 0 || zSize % 32 != 0)
            throw new IllegalArgumentException("Incompatible parcel grid");
        this.floors = floors;
    }

    /** Lower unusually high samples until neighboring lots can be linked by single steps. */
    void limit() {
        for (int i = 0; i < floors.length; i++) {
            if (i % width > 0) floors[i] = Math.min(floors[i], floors[i - 1] + 3);
            if (i >= width) floors[i] = Math.min(floors[i], floors[i - width] + 3);
        }
        for (int i = floors.length - 1; i >= 0; i--) {
            if (i % width < width - 1) floors[i] = Math.min(floors[i], floors[i + 1] + 3);
            if (i + width < floors.length) floors[i] = Math.min(floors[i], floors[i + width] + 3);
        }
    }

    int shift(int x, int z) {
        int col = (x + 2) / 16, row = (z + 2) / 16;
        int i = Math.max(0, col - 1), j = Math.max(0, row - 1);
        int k = Math.min(col, width - 1), l = Math.min(row, depth - 1);
        double u = Math.clamp((x - col * 16 + 3) / 5.0, 0, 1);
        double v = Math.clamp((z - row * 16 + 3) / 5.0, 0, 1);
        double a = floors[i + width * j] * (1-u) + floors[k + width * j] * u;
        double b = floors[i + width * l] * (1-u) + floors[k + width * l] * u;
        return (int) Math.round(a * (1-v) + b * v);
    }
}
