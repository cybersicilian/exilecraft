package com.cybersicilian.exile_wilderness.geo.drainage;

import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;

/**
 * The land read on a coarse square grid for the drainage plan: each cell's surface (its top solid block, so a cell
 * under the sea holds its sea floor), the sea level, and the circle past which everything is open sea. The grid is
 * centred on the world's origin and runs a little past the circle, so the sea surrounds the land on every side.
 *
 * <p>The overworld is the map of a sphere (docs/globe.md § Generated on the sphere): a cell {@code r} out stands for
 * {@code areaScale(r)} cells of ball, and a step along the rim covers less ground than its map length. With a
 * {@code sphere} radius the grid says so ({@link #area}, {@link #step}), so the plan gathers rain and measures lengths
 * on the ball (#1616); without one (0) it is flat, every cell one cell of ground.
 *
 * <p>Plain numbers, no Minecraft types: the mod fills {@link #surface} from the terrain noise, tests by hand.
 *
 * @param cell     blocks per cell side
 * @param origin   the block coordinate of cell 0's west (and north) edge, the same on both axes
 * @param size     cells per side
 * @param radius   the land's radius; cells whose centre lies past it are open sea (the sink every route reaches)
 * @param seaLevel the world's sea level: still sea water's top block is one below it
 * @param surface  each cell's top solid block, row by row ({@link #index})
 * @param sphere   the radius of the sphere the map stands for, in blocks; 0 for flat ground
 */
public record DrainageGrid(int cell, int origin, int size, int radius, int seaLevel, int[] surface, double sphere) {
    /** A flat grid. */
    public DrainageGrid(int cell, int origin, int size, int radius, int seaLevel, int[] surface) {
        this(cell, origin, size, radius, seaLevel, surface, 0);
    }

    /** A grid reaching margin cells past the circle of radius, with every surface at seaLevel (to be filled in). */
    public static DrainageGrid around(int radius, int cell, int seaLevel, int margin) {
        int half = (int) Math.ceil((double) radius / cell) + margin;
        int size = 2 * half;
        int[] surface = new int[size * size];
        java.util.Arrays.fill(surface, seaLevel);
        return new DrainageGrid(cell, -half * cell, size, radius, seaLevel, surface);
    }

    /** The same grid, sharing its surface, read as the map of a sphere of this radius (0: flat). */
    public DrainageGrid onSphere(double sphereRadius) {
        return new DrainageGrid(cell, origin, size, radius, seaLevel, surface, Math.max(0, sphereRadius));
    }

    /** How many cells of ground a cell stands for: areaScale at its centre on a sphere, 1 on flat ground. */
    public double area(int index) {
        return sphere > 0 ? GlobeMap.areaScale(Math.hypot(centre(col(index)), centre(row(index))), sphere) : 1;
    }

    /** Blocks of ground from one cell's centre to a neighbour's (or any cell's, by its map step). */
    public double step(int from, int to) {
        double dx = (double) (col(to) - col(from)) * cell;
        double dz = (double) (row(to) - row(from)) * cell;
        return sphere > 0 ? GlobeMap.stepLen(centre(col(from)), centre(row(from)), dx, dz, sphere) : Math.hypot(dx, dz);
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
