package com.cybersicilian.exile.rules.sky;

/** A 3x3 rotation matrix, row by row; {@link #apply} is the matrix times a column vector. */
public record Rotation(double m00, double m01, double m02,
                       double m10, double m11, double m12,
                       double m20, double m21, double m22) {
    public static final Rotation IDENTITY = new Rotation(1, 0, 0, 0, 1, 0, 0, 0, 1);

    /** The rotation that takes the x, y and z axes to these three (orthonormal, right-handed) directions. */
    public static Rotation columns(Dir x, Dir y, Dir z) {
        return new Rotation(x.x(), y.x(), z.x(), x.y(), y.y(), z.y(), x.z(), y.z(), z.z());
    }

    /** A turn of {@code radians} about +z, counter-clockwise looking down it. */
    public static Rotation aboutZ(double radians) {
        double c = Math.cos(radians), s = Math.sin(radians);
        return new Rotation(c, -s, 0, s, c, 0, 0, 0, 1);
    }

    /** A turn of {@code radians} about a unit axis, counter-clockwise looking down it (Rodrigues). */
    public static Rotation about(Dir axis, double radians) {
        double c = Math.cos(radians), s = Math.sin(radians), t = 1 - c;
        double x = axis.x(), y = axis.y(), z = axis.z();
        return new Rotation(
                t * x * x + c, t * x * y - s * z, t * x * z + s * y,
                t * x * y + s * z, t * y * y + c, t * y * z - s * x,
                t * x * z - s * y, t * y * z + s * x, t * z * z + c);
    }

    public Dir apply(double x, double y, double z) {
        return new Dir(m00 * x + m01 * y + m02 * z, m10 * x + m11 * y + m12 * z, m20 * x + m21 * y + m22 * z);
    }

    public Dir apply(Dir v) {
        return apply(v.x(), v.y(), v.z());
    }

    /** This rotation after {@code o}: {@code this.times(o).apply(v) == this.apply(o.apply(v))}. */
    public Rotation times(Rotation o) {
        return new Rotation(
                m00 * o.m00 + m01 * o.m10 + m02 * o.m20, m00 * o.m01 + m01 * o.m11 + m02 * o.m21, m00 * o.m02 + m01 * o.m12 + m02 * o.m22,
                m10 * o.m00 + m11 * o.m10 + m12 * o.m20, m10 * o.m01 + m11 * o.m11 + m12 * o.m21, m10 * o.m02 + m11 * o.m12 + m12 * o.m22,
                m20 * o.m00 + m21 * o.m10 + m22 * o.m20, m20 * o.m01 + m21 * o.m11 + m22 * o.m21, m20 * o.m02 + m21 * o.m12 + m22 * o.m22);
    }

    public Rotation transposed() {
        return new Rotation(m00, m10, m20, m01, m11, m21, m02, m12, m22);
    }

    /** The same rotation as a unit quaternion {x, y, z, w}, for renderers. */
    public double[] quaternion() {
        double trace = m00 + m11 + m22;
        double x, y, z, w;
        if (trace > 0) {
            double s = Math.sqrt(trace + 1) * 2;
            w = s / 4;
            x = (m21 - m12) / s;
            y = (m02 - m20) / s;
            z = (m10 - m01) / s;
        } else if (m00 > m11 && m00 > m22) {
            double s = Math.sqrt(1 + m00 - m11 - m22) * 2;
            w = (m21 - m12) / s;
            x = s / 4;
            y = (m01 + m10) / s;
            z = (m02 + m20) / s;
        } else if (m11 > m22) {
            double s = Math.sqrt(1 + m11 - m00 - m22) * 2;
            w = (m02 - m20) / s;
            x = (m01 + m10) / s;
            y = s / 4;
            z = (m12 + m21) / s;
        } else {
            double s = Math.sqrt(1 + m22 - m00 - m11) * 2;
            w = (m10 - m01) / s;
            x = (m02 + m20) / s;
            y = (m12 + m21) / s;
            z = s / 4;
        }
        double n = Math.sqrt(x * x + y * y + z * z + w * w);
        return new double[]{x / n, y / n, z / n, w / n};
    }
}
