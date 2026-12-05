package com.cybersicilian.exile.rules.sky;

/**
 * A 3-vector, usually a direction. Unless a method says otherwise it is in Minecraft's world axes: x east on the map,
 * y up, z south on the map (so map north is -z).
 */
public record Dir(double x, double y, double z) {
    public static final Dir UP = new Dir(0, 1, 0);

    public double dot(Dir o) {
        return x * o.x + y * o.y + z * o.z;
    }

    public Dir cross(Dir o) {
        return new Dir(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x);
    }

    public Dir scale(double k) {
        return new Dir(x * k, y * k, z * k);
    }

    public Dir plus(Dir o) {
        return new Dir(x + o.x, y + o.y, z + o.z);
    }

    public double length() {
        return Math.sqrt(dot(this));
    }

    /** This direction at unit length; the zero vector stays zero. */
    public Dir unit() {
        double l = length();
        return l == 0 ? this : scale(1 / l);
    }

    /** Degrees above the horizon (negative below it). */
    public double altitude() {
        double l = length();
        return l == 0 ? 0 : Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, y / l))));
    }

    /** The horizontal part, at unit length; due east (+x) when this points straight up or down. */
    public Dir horizontal() {
        double h = Math.hypot(x, z);
        return h < 1e-12 ? new Dir(1, 0, 0) : new Dir(x / h, 0, z / h);
    }
}
