package com.cybersicilian.exile.rules.scene;

/** A point or offset in three dimensions, with no game types, so camera math can be tested anywhere. */
public record V3(double x, double y, double z) {
    public static final V3 ZERO = new V3(0, 0, 0);

    public V3 add(V3 o) { return new V3(x + o.x, y + o.y, z + o.z); }

    public V3 sub(V3 o) { return new V3(x - o.x, y - o.y, z - o.z); }

    public V3 scale(double s) { return new V3(x * s, y * s, z * s); }

    public double length() { return Math.sqrt(x * x + y * y + z * z); }

    public V3 lerp(V3 to, double t) { return add(to.sub(this).scale(t)); }

    /**
     * Uniform Catmull-Rom through {@code p1} (u = 0) and {@code p2} (u = 1), shaped by the neighbours {@code p0} and
     * {@code p3}: the curve passes through every key and turns smoothly at each.
     */
    public static V3 catmullRom(V3 p0, V3 p1, V3 p2, V3 p3, double u) {
        double u2 = u * u, u3 = u2 * u;
        double a = -0.5 * u3 + u2 - 0.5 * u;
        double b = 1.5 * u3 - 2.5 * u2 + 1.0;
        double c = -1.5 * u3 + 2.0 * u2 + 0.5 * u;
        double d = 0.5 * u3 - 0.5 * u2;
        return new V3(a * p0.x + b * p1.x + c * p2.x + d * p3.x,
                a * p0.y + b * p1.y + c * p2.y + d * p3.y,
                a * p0.z + b * p1.z + c * p2.z + d * p3.z);
    }

    /** The yaw and pitch (degrees, Minecraft's convention: yaw 0 faces +z, pitch up is negative) looking along this. */
    public double[] yawPitch() {
        double yaw = Math.toDegrees(Math.atan2(z, x)) - 90.0;
        double pitch = -Math.toDegrees(Math.atan2(y, Math.sqrt(x * x + z * z)));
        return new double[] {yaw, pitch};
    }
}
