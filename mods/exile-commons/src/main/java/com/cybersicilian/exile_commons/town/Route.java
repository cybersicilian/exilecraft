package com.cybersicilian.exile_commons.town;

import java.util.ArrayList;
import java.util.List;

/**
 * The line a road takes on the ground: an ordered list of points (block x and z), with the distance walked along it.
 * A town link keeps one ({@link Transport.Link#route}); travelers walk it and road builders lay blocks on it. Points
 * come from a straight line between two towns ({@link #straight}) or from a road a player charted (Via Romana's
 * nodes). Immutable, no Minecraft types.
 */
public final class Route {
    /** Blocks between points when a straight route is cut up: Via Romana spaces its nodes 4 to 8 apart. */
    public static final int SPACING = 6;

    private final int[] xs;
    private final int[] zs;
    /** Distance walked from the first point to point i. */
    private final double[] along;

    private Route(int[] xs, int[] zs) {
        if (xs.length < 2 || xs.length != zs.length) throw new IllegalArgumentException("a route needs two points");
        this.xs = xs;
        this.zs = zs;
        this.along = new double[xs.length];
        for (int i = 1; i < xs.length; i++) along[i] = along[i - 1] + Math.hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1]);
    }

    /** A route through these points, as {x, z} pairs in walking order. */
    public static Route of(List<int[]> points) {
        int[] xs = new int[points.size()], zs = new int[points.size()];
        for (int i = 0; i < xs.length; i++) {
            xs[i] = points.get(i)[0];
            zs[i] = points.get(i)[1];
        }
        return new Route(xs, zs);
    }

    /** The straight line from one point to another, with a point every {@link #SPACING} blocks. */
    public static Route straight(int ax, int az, int bx, int bz) {
        double d = Math.hypot(bx - ax, bz - az);
        int steps = Math.max(1, (int) Math.ceil(d / SPACING));
        List<int[]> points = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++) {
            double f = (double) i / steps;
            points.add(new int[] {(int) Math.round(ax + (bx - ax) * f), (int) Math.round(az + (bz - az) * f)});
        }
        return of(points);
    }

    public int size() {
        return xs.length;
    }

    public int x(int i) {
        return xs[i];
    }

    public int z(int i) {
        return zs[i];
    }

    public double length() {
        return along[along.length - 1];
    }

    /** The same road walked the other way. */
    public Route reversed() {
        int n = xs.length;
        int[] rx = new int[n], rz = new int[n];
        for (int i = 0; i < n; i++) {
            rx[i] = xs[n - 1 - i];
            rz[i] = zs[n - 1 - i];
        }
        return new Route(rx, rz);
    }

    /** Does the route start nearer (x, z) than it ends? Used to orient a link's route from one of its towns. */
    public boolean startsNear(double x, double z) {
        return Math.hypot(xs[0] - x, zs[0] - z) <= Math.hypot(xs[xs.length - 1] - x, zs[zs.length - 1] - z);
    }

    /** The point a share {@code fraction} (0 to 1) of the way along, as {x, z}. */
    public double[] at(double fraction) {
        double want = clamp(fraction) * length();
        int i = 1;
        while (i < along.length - 1 && along[i] < want) i++;
        double seg = along[i] - along[i - 1];
        double t = seg <= 0 ? 1 : (want - along[i - 1]) / seg;
        return new double[] {xs[i - 1] + (xs[i] - xs[i - 1]) * t, zs[i - 1] + (zs[i] - zs[i - 1]) * t};
    }

    /** The share of the way at the point on the route nearest (x, z). */
    public double fractionAt(double x, double z) {
        double total = length();
        if (total <= 0) return 1;
        double best = Double.MAX_VALUE, bestAlong = 0;
        for (int i = 1; i < xs.length; i++) {
            double ax = xs[i - 1], az = zs[i - 1], dx = xs[i] - ax, dz = zs[i] - az;
            double len2 = dx * dx + dz * dz;
            double t = len2 <= 0 ? 0 : clamp(((x - ax) * dx + (z - az) * dz) / len2);
            double px = ax + dx * t, pz = az + dz * t;
            double d = (x - px) * (x - px) + (z - pz) * (z - pz);
            if (d < best) {
                best = d;
                bestAlong = along[i - 1] + Math.sqrt(len2) * t;
            }
        }
        return bestAlong / total;
    }

    /** The index of the last point at or before a share {@code fraction} of the way. */
    public int pointBefore(double fraction) {
        double want = clamp(fraction) * length();
        int i = 0;
        while (i < along.length - 1 && along[i + 1] <= want) i++;
        return i;
    }

    /** Flat {x0, z0, x1, z1, ...} for saving. */
    public int[] flat() {
        int[] out = new int[xs.length * 2];
        for (int i = 0; i < xs.length; i++) {
            out[2 * i] = xs[i];
            out[2 * i + 1] = zs[i];
        }
        return out;
    }

    /** Reads {@link #flat}; null when there are fewer than two points. */
    public static Route fromFlat(int[] flat) {
        if (flat == null || flat.length < 4 || flat.length % 2 != 0) return null;
        List<int[]> points = new ArrayList<>(flat.length / 2);
        for (int i = 0; i < flat.length; i += 2) points.add(new int[] {flat[i], flat[i + 1]});
        return of(points);
    }

    static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
