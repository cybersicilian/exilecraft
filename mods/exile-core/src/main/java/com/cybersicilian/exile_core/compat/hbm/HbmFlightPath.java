package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile.rules.world.Geo;
import com.cybersicilian.exile_core.geo.GeoFrames;
import com.hbm.ntm.api.FlightPath;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The nuclear port's {@link FlightPath}, answered by the globe (#2528): a strategic missile flies the great circle
 * between pad and target. The overworld's map is its sphere's azimuthal-equidistant projection round the Foundry
 * (docs/globe.md, {@link Geo}), so a point's distance from the centre is its colatitude and its bearing its longitude;
 * the track is the slerp between the two points on the sphere, carried back to the map. Until the overworld's frame is
 * known (before the server publishes it), the port's straight line stands.
 */
final class HbmFlightPath implements FlightPath {
    private HbmFlightPath() {}

    static void install() { FlightPath.install(new HbmFlightPath()); }

    private static Geo.Frame frame() { return GeoFrames.server(Level.OVERWORLD); }

    @Override
    public Vec3 at(Vec3 from, Vec3 to, double t) {
        Geo.Frame f = frame();
        if (f == null) return STRAIGHT.at(from, to, t);
        double[] a = sphere(from, f.pole()), b = sphere(to, f.pole());
        double omega = Math.acos(Math.max(-1, Math.min(1, a[0] * b[0] + a[1] * b[1] + a[2] * b[2])));
        if (omega < 1e-9 || Math.PI - omega < 1e-6) return STRAIGHT.at(from, to, t);
        double s = Math.sin(omega), wa = Math.sin((1 - t) * omega) / s, wb = Math.sin(t * omega) / s;
        double[] v = {wa * a[0] + wb * b[0], wa * a[1] + wb * b[1], wa * a[2] + wb * b[2]};
        return map(v, f.pole(), from.y + (to.y - from.y) * t);
    }

    @Override
    public double length(Vec3 from, Vec3 to) {
        Geo.Frame f = frame();
        if (f == null) return STRAIGHT.length(from, to);
        double[] a = sphere(from, f.pole()), b = sphere(to, f.pole());
        double omega = Math.acos(Math.max(-1, Math.min(1, a[0] * b[0] + a[1] * b[1] + a[2] * b[2])));
        return omega * f.pole() / Math.PI;   // the sphere's radius is pole / pi on this map
    }

    /** A map point as a unit vector: y toward the Foundry (north), x and z its bearing. */
    private static double[] sphere(Vec3 p, double pole) {
        double colat = Math.PI * Math.min(1, Math.hypot(p.x, p.z) / pole);
        double lon = Math.atan2(p.x, p.z);
        return new double[] {Math.sin(colat) * Math.sin(lon), Math.cos(colat), Math.sin(colat) * Math.cos(lon)};
    }

    private static Vec3 map(double[] v, double pole, double y) {
        double n = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        double colat = Math.acos(Math.max(-1, Math.min(1, v[1] / n)));
        double lon = Math.atan2(v[0], v[2]);
        double r = colat / Math.PI * pole;
        return new Vec3(r * Math.sin(lon), y, r * Math.cos(lon));
    }
}
