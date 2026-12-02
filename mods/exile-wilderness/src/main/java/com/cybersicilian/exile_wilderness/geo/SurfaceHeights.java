package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.geo.drainage.DrainageGrid;

/**
 * Ground heights for reading features: the drainage plan's surface where there is a plan (every cell's top block, read
 * once at seed time and kept with the level), eased between cell centres; else the terrain's own. In game a terrain
 * height is a noise column and the dear part of any reading (the plan's first read takes a minute, #1619), so the
 * features add none of their own. Cells are 32 blocks, finer than the lattice the features are read on.
 */
final class SurfaceHeights {
    private final Terrain terrain;
    /** The plan's grid, or null when there is no plan. */
    private final DrainageGrid grid;

    private SurfaceHeights(Terrain terrain, DrainageGrid grid) {
        this.terrain = terrain;
        this.grid = grid;
    }

    static SurfaceHeights of(Geography geo) {
        return new SurfaceHeights(geo.terrain(), geo.watercourses().map(w -> w.channel().plan().grid()).orElse(null));
    }

    /** The ground (or sea floor) height at a column. */
    int at(int x, int z) {
        if (grid == null) {
            return terrain.height(x, z);
        }
        double fx = (x - grid.origin()) / (double) grid.cell() - 0.5;
        double fz = (z - grid.origin()) / (double) grid.cell() - 0.5;
        int i = (int) Math.floor(fx);
        int j = (int) Math.floor(fz);
        if (!grid.inside(i, j) || !grid.inside(i + 1, j + 1)) {
            return terrain.height(x, z); // off the plan's grid: past the Boundary Seas' margin
        }
        double tx = fx - i;
        double tz = fz - j;
        double top = surface(i, j) * (1 - tx) + surface(i + 1, j) * tx;
        double bottom = surface(i, j + 1) * (1 - tx) + surface(i + 1, j + 1) * tx;
        return (int) Math.round(top * (1 - tz) + bottom * tz);
    }

    private int surface(int i, int j) {
        return grid.surface()[grid.index(i, j)];
    }
}
