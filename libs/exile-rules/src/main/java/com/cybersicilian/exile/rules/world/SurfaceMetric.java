package com.cybersicilian.exile.rules.world;

/**
 * How long a world's map steps are on the ground the map stands for. The overworld is the azimuthal-equidistant map of
 * a sphere (docs/globe.md § Generated on the sphere): distance out from the centre is true, but along the rim the map
 * stretches, so a step there covers less ground than its map length. {@link #FLAT} is a world whose map is the ground.
 * Road planning, town links and anything else that measures a route asks the world's metric instead of
 * {@code Math.hypot}, so lengths count on the ground everywhere. The live one for a dimension is
 * {@code ExileServices.surface(dimension)}.
 */
public interface SurfaceMetric {
    /** A world whose map is the ground: every length is its map length. */
    SurfaceMetric FLAT = new SurfaceMetric() {
        @Override
        public double step(double x, double z, double dx, double dz) {
            return Math.hypot(dx, dz);
        }

        @Override
        public double distance(double ax, double az, double bx, double bz) {
            return Math.hypot(bx - ax, bz - az);
        }
    };

    /** The true length of a short map step ({@code dx}, {@code dz}) taken at ({@code x}, {@code z}). */
    double step(double x, double z, double dx, double dz);

    /** The true distance between two map points: the shortest way over the ground. */
    double distance(double ax, double az, double bx, double bz);

    /**
     * A cheap lower bound on {@link #distance}, for a search's heuristic: never more than the summed steps of any
     * path between the points. The distance itself by default.
     */
    default double bound(double ax, double az, double bx, double bz) {
        return distance(ax, az, bx, bz);
    }
}
