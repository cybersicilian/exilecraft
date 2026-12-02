package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;

/**
 * Lengths and amounts measured on the ball a map draws (docs/globe.md § Generated on the sphere, GlobeMap), or on the
 * map itself when it is flat (radius 0: test grids). Region growth reads it from its Cells, so the same code serves
 * both: distances are great-circle, steps their true length, and counted things are kept in proportion to ball area.
 */
record Ball(double radius) {
    static Ball of(Cells cells) {
        return new Ball(cells.sphereRadius());
    }

    boolean flat() {
        return radius <= 0;
    }

    /** Distance between two map points: great-circle on the ball, straight on a flat map. */
    double dist(double ax, double az, double bx, double bz) {
        return flat() ? Math.hypot(bx - ax, bz - az) : GlobeMap.arc(ax, az, bx, bz, radius);
    }

    /** The true length of a short map step (dx, dz) taken at (x, z), in the step's own units. */
    double step(double x, double z, double dx, double dz) {
        return flat() ? Math.hypot(dx, dz) : GlobeMap.stepLen(x, z, dx, dz, radius);
    }

    /** The chance a counted thing at (x, z) is kept: its ball area per map area (1 on a flat map, 0 past the pole). */
    double keep(double x, double z) {
        return flat() ? 1 : GlobeMap.areaScale(Math.hypot(x, z), radius);
    }

    /** True for a map point on the ball: not past the south pole. */
    boolean on(double x, double z) {
        return flat() || Math.hypot(x, z) <= GlobeMap.poleDistance(radius);
    }

    /** The map box {minX, minZ, maxX, maxZ} holding every point within distance d of (x, z). */
    double[] box(double x, double z, double d) {
        return flat() ? new double[] {x - d, z - d, x + d, z + d} : GlobeMap.reachBox(x, z, d, radius);
    }

    /** The point a map position stands for, for comparing chords in loops: on the ball, or {x, 0, z} when flat. */
    double[] point(double x, double z) {
        return flat() ? new double[] {x, 0, z} : GlobeMap.toSphere(x, z, radius);
    }

    /** The squared chord between points() a distance d apart. */
    double chord2For(double d) {
        return flat() ? d * d : GlobeMap.chord2For(d, radius);
    }

    /**
     * A smooth seeded field in [0, 1) at a map point, sampled where the point stands (rule 1: on the ball, so it doesn't
     * streak out toward the rim), with its lattice {@code scale} blocks apart.
     */
    double field(long seed, double x, double z, double scale, int salt) {
        double[] p = point(x, z);
        return Seeded.noise3(seed, p[0] / scale, p[1] / scale, p[2] / scale, salt);
    }
}
