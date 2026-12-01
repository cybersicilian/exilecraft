package com.cybersicilian.exile_wilderness.geo.drainage;

/**
 * The land read on a coarse square grid for the drainage plan: each cell's surface (its top solid block, so a cell
 * under the sea holds its sea floor), the sea level, and the circle past which everything is open sea. The grid is
 * centred on the world's origin and runs a little past the circle, so the sea surrounds the land on every side.
 *
 * <p>Plain numbers, no Minecraft types: the mod fills {@link #surface} from the terrain noise, tests by hand.
 *
 * @param cell     blocks per cell side
 * @param origin   the block coordinate of cell 0's west (and north) edge, the same on both axes
 * @param size     cells per side
 * @param radius   the land's radius; cells whose centre lies past it are open sea (the sink every route reaches)
 * @param seaLevel the world's sea level: still sea water's top block is one below it
 * @param surface  each cell's top solid block, row by row ({@link #index})
 */
public record DrainageGrid(int cell, int origin, int size, int radius, int seaLevel, int[] surface) {
    /** A grid reaching margin cells past the circle of radius, with every surface at seaLevel (to be filled in). */
    public static DrainageGrid around(int radius, int cell, int seaLevel, int margin) {
        int half = (int) Math.ceil((double) radius / cell) + margin;
        int size = 2 * half;
        int[] surface = new int[size * size];
        java.util.Arrays.fill(surface, seaLevel);
        return new DrainageGrid(cell, -half * cell, size, radius, seaLevel, surface);
    }

    public int index(int i, int j) {
        return j * size + i;
    }

    public int col(int index) {
        return index % size;
    }

    public int row(int index) {
        return index / size;
    }

    public boolean inside(int i, int j) {
        return i >= 0 && j >= 0 && i < size && j < size;
    }

    /** The cell holding a block coordinate (either axis). */
    public int cellOf(int block) {
        return Math.floorDiv(block - origin, cell);
    }

    /** A cell's centre in blocks (either axis). */
    public double centre(int i) {
        return origin + (i + 0.5) * cell;
    }

    /** True for open sea past the land's circle. */
    public boolean sink(int index) {
        double x = centre(col(index));
        double z = centre(row(index));
        return x * x + z * z > (double) radius * radius;
    }

    /** True where the land lies under still water at sea level: its top solid block is below the water's top. */
    public boolean water(int index) {
        return surface[index] < seaLevel - 1;
    }

    /** The highest a channel's water may stand here: one below the ground, never below the sea's own top. */
    public int top(int index) {
        return water(index) ? seaLevel - 1 : Math.max(surface[index] - 1, seaLevel - 1);
    }

    public int cells() {
        return size * size;
    }
}
