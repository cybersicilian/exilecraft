package com.cybersicilian.exile.rules.alchemy;

/**
 * A point or step in the cauldron (#1219): {@link Vec2}'s plan (east +x, north +y) plus depth, +z rising into the
 * steam above the liquid and -z sinking into the sediment below. Herbs and creatures steer across the plan; reagents
 * move the brew up or down. Turning (a salt) is about the vertical axis, so it never changes depth.
 */
public record Vec3(double x, double y, double z) {
    public static final Vec3 ZERO = new Vec3(0, 0, 0);

    /** A point on the plan, at depth {@code z}. */
    public static Vec3 of(Vec2 plan, double z) { return new Vec3(plan.x(), plan.y(), z); }

    /** The plan view: east and north, depth dropped. */
    public Vec2 flat() { return new Vec2(x, y); }

    public Vec3 plus(Vec3 o) { return new Vec3(x + o.x, y + o.y, z + o.z); }

    public Vec3 minus(Vec3 o) { return new Vec3(x - o.x, y - o.y, z - o.z); }

    public Vec3 scale(double k) { return new Vec3(x * k, y * k, z * k); }

    public double length() { return Math.sqrt(dot(this)); }

    public double distance(Vec3 o) { return minus(o).length(); }

    public double dot(Vec3 o) { return x * o.x + y * o.y + z * o.z; }

    public Vec3 lerp(Vec3 to, double t) { return new Vec3(x + (to.x - x) * t, y + (to.y - y) * t, z + (to.z - z) * t); }

    /** Turns this point clockwise about the vertical axis by {@code degrees} (seen from above, north up); depth stays. */
    public Vec3 rotate(double degrees) { return of(flat().rotate(degrees), z); }

    /** The same point at depth {@code nz}. */
    public Vec3 atDepth(double nz) { return new Vec3(x, y, nz); }

    /** True when every coordinate is within {@code eps} of the other point's. */
    public boolean near(Vec3 o, double eps) {
        return Math.abs(x - o.x) <= eps && Math.abs(y - o.y) <= eps && Math.abs(z - o.z) <= eps;
    }
}
