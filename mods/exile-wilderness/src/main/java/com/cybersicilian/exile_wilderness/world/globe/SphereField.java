package com.cybersicilian.exile_wilderness.world.globe;

import java.util.function.DoubleUnaryOperator;

/**
 * Where a layer's noise is read on its ball (docs/globe.md § Generated on the sphere, rule 1; #1614). One rule for
 * every noise, 2D or 3D: the block at map column (x, z) and height y reads at {@code n * (R * xzScale + y * yScale)},
 * n the unit direction of the column's sphere point. A 2D field (y scale 0) is read on the ball with its horizontal
 * scale on all three axes; a 3D one on a shell, its height along the radius and its horizontal scale across it, so a
 * feature keeps its proportions on the ball and runs long along the rim on the map. The warp is applied across the
 * surface (its radial part dropped). A column past the rim is folded over the pole first, so it reads what the column
 * across the pole reads, where SeaWrap lands a ship. Pure, like GlobeMap: the sphere density functions and the surface
 * noises evaluate vanilla's noise at the points this gives, and tests use a stand-in noise.
 */
public final class SphereField {
    private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));

    /** The turn of the offset noise's axes for each component of the warp (see {@link #shift}). */
    public static final int SHIFT_X = 0;
    public static final int SHIFT_Y = 1;
    public static final int SHIFT_Z = 2;

    /** A 3D noise: vanilla's NormalNoise in game, a stand-in in tests. */
    @FunctionalInterface
    public interface Noise3 {
        double at(double x, double y, double z);
    }

    private SphereField() {
    }

    /** Each thread's last block column, its ball and its point (see {@link #point(int, int, double)}). */
    private static final ThreadLocal<Column> LAST = ThreadLocal.withInitial(Column::new);

    private static final class Column {
        private int x;
        private int z;
        private double radius = Double.NaN;
        private double[] point;
    }

    /**
     * {@link #point(double, double, double)} for a block column, remembered per thread (#1637). A chunk's noise fill
     * reads its interpolated noises at every cell height of a column in turn, and a warped read's shifts read the same
     * column again, so most reads repeat the last column. The array is shared: read it, never change it. A new column
     * gets a new array, so one still held stays as it was.
     */
    public static double[] point(int x, int z, double radius) {
        Column c = LAST.get();
        if (c.x != x || c.z != z || c.radius != radius) {
            c.point = point((double) x, (double) z, radius);
            c.x = x;
            c.z = z;
            c.radius = radius;
        }
        return c.point;
    }

    /** The sphere point (blocks, +Y toward the centre's pole) a map column stands for; past the rim, over the pole. */
    public static double[] point(double x, double z, double radius) {
        double pole = GlobeMap.poleDistance(radius);
        if (x * x + z * z > pole * pole) {
            double[] in = GlobeMap.overPole(x, z, pole);
            return GlobeMap.toSphere(in[0], in[1], radius);
        }
        return GlobeMap.toSphere(x, z, radius);
    }

    /**
     * A noise read at sphere point {@code p} ({@link #lift}: times the horizontal scale, raised {@code rise}, the
     * column's y times the vertical scale, along the radius), warped by (wx, wy, wz) across the surface: the warp's
     * part along the radius is dropped, so it moves the read over the ball the same every way and everywhere, with no
     * pole where east and north turn round.
     */
    public static double sample(Noise3 noise, double[] p, double radius, double xzScale, double rise,
                                double wx, double wy, double wz) {
        double s = xzScale + rise / radius - (p[0] * wx + p[1] * wy + p[2] * wz) / (radius * radius);
        return noise.at(p[0] * s + wx, p[1] * s + wy, p[2] * s + wz);
    }

    /** The read point for sphere point {@code p}: {@code n * (radius * scale + rise)}, n the direction of p. */
    public static double[] lift(double[] p, double radius, double scale, double rise) {
        double s = scale + rise / radius;
        return new double[] {p[0] * s, p[1] * s, p[2] * s};
    }

    /**
     * Where a surface noise read lands on the ball: SurfaceSystem and the surface rules read at (x * scale, y,
     * z * scale) for column (x, z), which on the ball is the column's sphere point lifted at that scale.
     */
    public static double[] read(double x, double y, double z, double scale, double radius) {
        return lift(point(x / scale, z / scale, radius), radius, scale, y);
    }

    /**
     * Vanilla's warp (shift_a, shift_b) on the ball: four times the offset noise at a quarter of the sphere point,
     * its axes turned by {@code turn} so each component reads a place of its own, as vanilla turns (x, 0, z) into
     * (z, x, 0). The ball needs a third component (SHIFT_Y) where a flat map needs two.
     */
    public static double shift(Noise3 offset, double[] p, int turn) {
        return offset.at(p[turn] * 0.25, p[(turn + 1) % 3] * 0.25, p[(turn + 2) % 3] * 0.25) * 4.0;
    }

    // Shares by area (rule 4, amounts count ball area): even samples of the map's disc and of the ball's cap, so a
    // share of one can be held to a share of the other (SeaShare).

    /** {@code n} map columns spread evenly by map area over the disc of this radius (a sunflower), as {x, z}. */
    public static double[][] evenOnMap(double reach, int n) {
        double[][] out = new double[n][];
        for (int i = 0; i < n; i++) {
            double r = reach * Math.sqrt((i + 0.5) / n);
            double a = i * GOLDEN;
            out[i] = new double[] {r * Math.cos(a), r * Math.sin(a)};
        }
        return out;
    }

    /** {@code n} map columns spread evenly by ball area over the cap within {@code reach} of the centre, as {x, z}. */
    public static double[][] evenOnBall(double reach, double sphereRadius, int n) {
        double low = Math.cos(Math.min(Math.PI, reach / sphereRadius));
        double[][] out = new double[n][];
        for (int i = 0; i < n; i++) {
            double r = sphereRadius * Math.acos(1 - (1 - low) * (i + 0.5) / n);
            double a = i * GOLDEN;
            out[i] = new double[] {r * Math.cos(a), r * Math.sin(a)};
        }
        return out;
    }

    /**
     * Where a monotone function crosses nought between {@code lo} and {@code hi}, rising or falling, by bisection;
     * the end nearer nought when it doesn't cross.
     */
    public static double root(DoubleUnaryOperator f, double lo, double hi, int steps) {
        double flo = f.applyAsDouble(lo);
        double fhi = f.applyAsDouble(hi);
        if (Math.signum(flo) == Math.signum(fhi)) {
            return Math.abs(flo) <= Math.abs(fhi) ? lo : hi;
        }
        for (int i = 0; i < steps; i++) {
            double mid = (lo + hi) / 2;
            double fm = f.applyAsDouble(mid);
            if (fm == 0) {
                return mid;
            }
            if (Math.signum(fm) == Math.signum(flo)) {
                lo = mid;
                flo = fm;
            } else {
                hi = mid;
            }
        }
        return (lo + hi) / 2;
    }
}
