package com.cybersicilian.exile.rules.motion;

/**
 * A quarter turn about a hinge line: what carries a panel from one resting place to the other (a door from shut to
 * open, a trapdoor from flat to upright, a gate leaf from across the gap to against its post). The hinge is read from
 * the two resting boxes alone, so any door, trapdoor or panel block whose open and shut shapes are one slab turned a
 * quarter about an edge gets a swing without per-block data.
 *
 * <p>Two such slabs overlap in a long thin column along that edge: its long axis is the hinge axis, its centre line
 * the pivot. Turning about that line by a quarter maps one slab onto the other exactly. The sign follows the
 * right-hand rule about the positive axis, the same convention as JOML's {@code rotationX/Y/Z}, so a client can hand
 * {@code sign * angle} straight to a pose.
 *
 * <p>Units are block-local (0 to 1). Pure: no Minecraft classes.
 */
public record Hinge(Axis axis, double pivotX, double pivotY, double pivotZ, int sign) {
    public enum Axis { X, Y, Z }

    /** A box in block-local units. */
    public record Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double extent(Axis a) {
            return switch (a) { case X -> maxX - minX; case Y -> maxY - minY; case Z -> maxZ - minZ; };
        }

        double[] center() { return new double[] {(minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2}; }

        Box intersect(Box o) {
            return new Box(Math.max(minX, o.minX), Math.max(minY, o.minY), Math.max(minZ, o.minZ),
                    Math.min(maxX, o.maxX), Math.min(maxY, o.maxY), Math.min(maxZ, o.maxZ));
        }
    }

    /** The overlap column must run at least this far along the hinge, */
    static final double MIN_LENGTH = 0.5;
    /** and be no thicker than this across it (a panel is a few pixels thick). */
    static final double MAX_THICKNESS = 0.3;
    /** How far the turned centre may miss the other box's centre before the shapes are judged not a quarter turn. */
    static final double FIT = 0.05;

    /**
     * The hinge that turns {@code from} onto {@code to}, or {@code null} when the two boxes are not one panel turned a
     * quarter about an edge (no overlap column, or the turn would not land on the other box).
     */
    public static Hinge solve(Box from, Box to) {
        Box overlap = from.intersect(to);
        Axis axis = null;
        for (Axis a : Axis.values()) {
            if (overlap.extent(a) <= 0) return null;
            if (overlap.extent(a) >= MIN_LENGTH) {
                if (axis != null) return null; // overlap is a slab, not a column: same orientation
                axis = a;
            }
        }
        if (axis == null) return null;
        for (Axis a : Axis.values()) if (a != axis && overlap.extent(a) > MAX_THICKNESS) return null;
        double[] p = overlap.center();
        int sign = pickSign(axis, p, from.center(), to.center());
        double[] landed = rotate(axis, p, from.center(), sign * Math.PI / 2);
        if (distance(landed, to.center()) > FIT) return null;
        return new Hinge(axis, p[0], p[1], p[2], sign);
    }

    /**
     * Which way (+1 or -1) a quarter turn about {@code axis} through {@code pivot} carries {@code from} nearer to
     * {@code to}. Also used for gate leaves, whose shapes do not change when they open.
     */
    public static int pickSign(Axis axis, double[] pivot, double[] from, double[] to) {
        double plus = distance(rotate(axis, pivot, from, Math.PI / 2), to);
        double minus = distance(rotate(axis, pivot, from, -Math.PI / 2), to);
        return plus <= minus ? 1 : -1;
    }

    /** {@code point} turned by {@code angle} radians about {@code axis} through {@code pivot} (right-hand rule). */
    public static double[] rotate(Axis axis, double[] pivot, double[] point, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        double x = point[0] - pivot[0], y = point[1] - pivot[1], z = point[2] - pivot[2];
        double[] r = switch (axis) {
            case X -> new double[] {x, y * c - z * s, y * s + z * c};
            case Y -> new double[] {x * c + z * s, y, -x * s + z * c};
            case Z -> new double[] {x * c - y * s, x * s + y * c, z};
        };
        return new double[] {r[0] + pivot[0], r[1] + pivot[1], r[2] + pivot[2]};
    }

    static double distance(double[] a, double[] b) {
        double dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
