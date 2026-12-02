package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile.rules.world.SurfaceMetric;

/**
 * The ground of a sphere's map, for roads and anything else that measures a route (#1617): a step's length is
 * {@link GlobeMap#stepLen}, a distance is the great circle ({@link GlobeMap#arc}), and the search bound is the chord
 * through the ball, which no path over the surface can beat. Exile Wilderness installs it for the overworld as
 * {@code ExileServices.surface} ({@link Globes}).
 *
 * @param radius the sphere's radius in blocks
 */
public record GlobeMetric(double radius) implements SurfaceMetric {
    @Override
    public double step(double x, double z, double dx, double dz) {
        return GlobeMap.stepLen(x, z, dx, dz, radius);
    }

    @Override
    public double distance(double ax, double az, double bx, double bz) {
        return GlobeMap.arc(ax, az, bx, bz, radius);
    }

    @Override
    public double bound(double ax, double az, double bx, double bz) {
        return Math.sqrt(GlobeMap.chord2(GlobeMap.toSphere(ax, az, radius), GlobeMap.toSphere(bx, bz, radius)));
    }
}
