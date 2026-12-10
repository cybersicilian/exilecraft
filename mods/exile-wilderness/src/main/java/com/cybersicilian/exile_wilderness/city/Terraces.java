package com.cybersicilian.exile_wilderness.city;

import java.util.List;

/**
 * The heights of a terraced city (#2264): concentric terraces, each a step above the one outside it. {@link #raise}
 * stands every cell on its terrace; {@link #climb}, once the streets are drawn, turns each street that crosses a
 * terrace's edge into a stair that climbs a block a cell into a slot cut in the terrace above, and makes every open
 * cell standing over lower ground a {@link CityGrid#LEDGE} (a retaining wall), so no building straddles two levels
 * and every open cell beside another stands at its height.
 */
public final class Terraces {
    private Terraces() {
    }

    /** Which terrace a distance from the centre stands on: 0 outermost, one more inside each terrace's edge. */
    static int level(List<Integer> edges, double d) {
        int lv = 0;
        for (int b : edges) {
            if (d < b) {
                lv++;
            }
        }
        return lv;
    }

    /** Every cell inside the wall to its terrace's height. */
    static void raise(CityStyle s, CityGrid g) {
        List<Integer> edges = s.terraceRadii();
        if (edges.isEmpty()) {
            return;
        }
        int step = s.layout().step();
        int r = s.innerRadius();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                g.height(x, z, level(edges, s.dist(x, z)) * step);
            }
        }
    }

    /**
     * Stairs where the streets cross a terrace's edge, then the retaining walls. A street cell within a step inside
     * an edge stands one block higher per cell it is in from the edge, so the stair meets the lower terrace one block
     * up and the upper at its own height.
     */
    static void climb(CityStyle s, CityGrid g) {
        List<Integer> edges = s.terraceRadii();
        if (edges.isEmpty()) {
            return;
        }
        int step = s.layout().step();
        int r = s.innerRadius();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                byte v = g.get(x, z);
                if (v != CityGrid.LANE && v != CityGrid.AVENUE) {
                    continue;
                }
                double d = s.dist(x, z);
                for (int i = 0; i < edges.size(); i++) {
                    int b = edges.get(i);
                    if (d < b && d >= b - step) {
                        g.height(x, z, i * step + Math.clamp((int) Math.ceil(b - d), 1, step));
                        break;
                    }
                }
            }
        }
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (g.get(x, z) == CityGrid.OPEN && overLower(g, x, z)) {
                    g.set(x, z, CityGrid.LEDGE);
                }
            }
        }
    }

    /** Whether a neighbour inside the city stands lower than this cell. */
    static boolean overLower(CityGrid g, int x, int z) {
        int h = g.height(x, z);
        for (Side sd : Side.values()) {
            int nx = x + sd.dx;
            int nz = z + sd.dz;
            if (g.get(nx, nz) != CityGrid.OUTSIDE && g.height(nx, nz) < h) {
                return true;
            }
        }
        return false;
    }

    /**
     * Which way a street cell's stair climbs: away from the street cell one block lower beside it, or null when none
     * is (the cell is paved flat). The stair takes the cell's paving block, so its back stands level with the cell's
     * ground and its front half a block above the lower cell's.
     */
    public static Side ascent(CityGrid g, int x, int z) {
        int h = g.height(x, z);
        for (Side sd : Side.values()) {
            int nx = x + sd.dx;
            int nz = z + sd.dz;
            if (CityGrid.street(g.get(nx, nz)) && g.height(nx, nz) == h - 1) {
                return sd.opposite();
            }
        }
        return null;
    }

    /** The side of a stair cell toward the street cell one block higher beside it, or null when none is. */
    public static Side upward(CityGrid g, int x, int z) {
        int h = g.height(x, z);
        for (Side sd : Side.values()) {
            int nx = x + sd.dx;
            int nz = z + sd.dz;
            if (CityGrid.street(g.get(nx, nz)) && g.height(nx, nz) == h + 1) {
                return sd;
            }
        }
        return null;
    }
}
