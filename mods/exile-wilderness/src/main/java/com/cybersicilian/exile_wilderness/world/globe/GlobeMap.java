package com.cybersicilian.exile_wilderness.world.globe;

/**
 * The geometry of a layer's disc read as a sphere map (docs/globe.md): an azimuthal-equidistant map with the north
 * pole at the centre, so a point's distance from the centre is its true distance from the pole and the rim is the
 * south pole. Generators measure on the ball through the sphere primitives (areaScale, toSphere, arc, stepLen; #1613).
 * Pure: no Minecraft classes, so it can move to the rules library unchanged.
 */
public final class GlobeMap {
    /** Closer to the centre than this, a point is the pole itself. */
    static final double POLE = 0.5;

    private GlobeMap() {
    }

    /**
     * The point on the far side of the sphere: {@code radius - r} out on the opposite bearing. Its own inverse
     * everywhere but the poles. The north pole (the centre) goes to the south pole, which is the whole rim; this
     * picks the point due south (+z), where the Rising stands.
     */
    public static double[] antipode(double x, double z, double radius) {
        double r = Math.hypot(x, z);
        if (r < POLE) {
            return new double[] {0, radius};
        }
        double k = (radius - r) / r;
        return new double[] {-x * k, -z * k};
    }

    /** How far the south pole (the rim) lies from the north pole on a sphere of this radius: half a great circle. */
    public static double poleDistance(double sphereRadius) {
        return Math.PI * sphereRadius;
    }

    /**
     * Over the south pole: a point {@code d} past the rim ({@code pole + d} out) is {@code d} short of it on the
     * opposite bearing, so a course straight out through the rim comes straight back in toward the centre. Heading
     * on the map is unchanged: outward on one bearing is inward on the opposite one. Inside the rim a point is
     * itself; one more than a whole pole-distance past it lands on the centre.
     */
    public static double[] overPole(double x, double z, double pole) {
        double r = Math.hypot(x, z);
        if (r <= pole) {
            return new double[] {x, z};
        }
        double k = Math.max(0, 2 * pole - r) / r;
        return new double[] {-x * k, -z * k};
    }

    /**
     * The yaw after the half turn about the east-west axis that a crossing through the centre makes: going down and
     * coming up turns a player over, so north and south swap and east and west stay (the turn
     * {@code SeeThroughPortals.Turn.FLIP} describes). A rotation, never a mirror.
     */
    public static float flipYaw(float yaw) {
        return 180f - yaw;
    }

    // Generated on the sphere (docs/globe.md, #1612): every generator works on the ball and the map only draws it.
    // These mirror tools/globe/js/sphere.js; R is the layer's sphere radius (3,189 for the overworld).

    /**
     * Sphere area per map area, and the rim's shrink, at {@code r} from the centre: sin(r/R)/(r/R). 1 at the
     * Foundry, 2/pi at the equator, 0 at the south pole. A map block {@code r} out stands for this much ball.
     */
    public static double areaScale(double r, double sphereRadius) {
        if (r < 1e-6) {
            return 1;
        }
        return Math.max(0, Math.sin(r / sphereRadius) / (r / sphereRadius));
    }

    /**
     * The point on the ball (blocks, +Y toward the Foundry) a map position stands for. Every noise read on the ball
     * passes through here (SphereField.point), so r is a plain square root: map coordinates never come near the
     * overflow or underflow that Math.hypot guards against, and hypot is about half the cost of a read's geometry
     * (#1637).
     */
    public static double[] toSphere(double x, double z, double sphereRadius) {
        double r = Math.sqrt(x * x + z * z);
        double t = areaScale(r, sphereRadius);
        return new double[] {x * t, sphereRadius * Math.cos(r / sphereRadius), z * t};
    }

    /** The map position of a point on the ball (any length; only its direction counts). The south pole maps due south. */
    public static double[] fromSphere(double sx, double sy, double sz, double sphereRadius) {
        double m = Math.sqrt(sx * sx + sy * sy + sz * sz);
        double phi = Math.acos(Math.max(-1, Math.min(1, m == 0 ? 1 : sy / m)));
        double h = Math.hypot(sx, sz);
        double r = sphereRadius * phi;
        if (h < 1e-9) {
            return new double[] {0, phi > Math.PI / 2 ? r : 0};
        }
        return new double[] {sx / h * r, sz / h * r};
    }

    /** Great-circle distance between two map positions: spacing, reach and route lengths are measured with this. */
    public static double arc(double ax, double az, double bx, double bz, double sphereRadius) {
        return arcOf(toSphere(ax, az, sphereRadius), toSphere(bx, bz, sphereRadius), sphereRadius);
    }

    /**
     * Great-circle distance between two points on the ball: the angle between them, as atan2 of their cross and dot
     * products, which is well conditioned everywhere. The chord's asin loses digits near the antipode, where the
     * chord is flat in the angle, and the points' own rounding then shows (#1637). Never less than the chord, which
     * on the ball it always exceeds: a map position past the pole lands inside the ball ({@link #toSphere}), and a
     * route's search bound (the chord, GlobeMetric) must still never beat its distance.
     */
    public static double arcOf(double[] a, double[] b, double sphereRadius) {
        double cx = a[1] * b[2] - a[2] * b[1];
        double cy = a[2] * b[0] - a[0] * b[2];
        double cz = a[0] * b[1] - a[1] * b[0];
        double dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
        double arc = sphereRadius * Math.atan2(Math.sqrt(cx * cx + cy * cy + cz * cz), dot);
        return Math.max(arc, Math.sqrt(chord2(a, b)));
    }

    /** Squared straight-line distance between two points on the ball. */
    public static double chord2(double[] a, double[] b) {
        double dx = a[0] - b[0];
        double dy = a[1] - b[1];
        double dz = a[2] - b[2];
        return dx * dx + dy * dy + dz * dz;
    }

    /** The squared chord spanning a great-circle distance: compare squared chords in loops instead of calling arc. */
    public static double chord2For(double distance, double sphereRadius) {
        double c = 2 * sphereRadius * Math.sin(Math.min(Math.PI, distance / sphereRadius) / 2);
        return c * c;
    }

    /**
     * The true length of a short map step ({@code dx}, {@code dz}) taken at ({@code x}, {@code z}): the part toward
     * the centre is true, the part along the rim shrinks by {@link #areaScale}.
     */
    public static double stepLen(double x, double z, double dx, double dz, double sphereRadius) {
        double r = Math.hypot(x, z);
        if (r < 1e-6) {
            return Math.hypot(dx, dz);
        }
        double ux = x / r;
        double uz = z / r;
        double k = areaScale(r, sphereRadius);
        double along = ux * dx + uz * dz;
        double across = ux * dz - uz * dx;
        return Math.sqrt(along * along + k * k * across * across);
    }

    /**
     * The map box {minX, minZ, maxX, maxZ} holding every point within great-circle distance {@code d} of
     * ({@code x}, {@code z}), for scanning a grid by reach. Out from the centre the reach is true; round it, a circle
     * of the ball spans the bearings within asin(sin(d/R) / sin(r/R)). A circle round either pole takes every bearing.
     */
    public static double[] reachBox(double x, double z, double d, double sphereRadius) {
        double pole = poleDistance(sphereRadius);
        double r = Math.hypot(x, z);
        double r0 = Math.max(0, r - d);
        double r1 = Math.min(pole, r + d);
        double s = Math.sin(d / sphereRadius) / Math.sin(r / sphereRadius);
        if (r - d <= 0 || r + d >= pole || !(s < 1)) {
            return new double[] {-r1, -r1, r1, r1};
        }
        double half = Math.asin(s);
        double at = Math.atan2(z, x);
        double[] box = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (double a : new double[] {at - half, at + half}) {
            widen(box, r0, a);
            widen(box, r1, a);
        }
        for (int q = -3; q <= 3; q++) { // the outer arc bulges past its ends where it crosses an axis
            double a = q * Math.PI / 2;
            if (a > at - half && a < at + half) {
                widen(box, r1, a);
            }
        }
        return box;
    }

    private static void widen(double[] box, double r, double bearing) {
        double x = r * Math.cos(bearing);
        double z = r * Math.sin(bearing);
        box[0] = Math.min(box[0], x);
        box[1] = Math.min(box[1], z);
        box[2] = Math.max(box[2], x);
        box[3] = Math.max(box[3], z);
    }
}
