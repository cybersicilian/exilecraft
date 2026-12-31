package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.client.ZoneMesh.Point;
import java.util.Arrays;

/** Pick the same two triangles that were painted. The view may show a hillside behind foliage.
 * Only for inspection. Terrain editing and work orders use their own real block and sight checks. */
final class ZonePick {
    private Point[] corners = new Point[256 * 4];
    private int[] owner = new int[256];
    private int size;
    private double lastX, lastY;
    private int result;
    private boolean sampled;

    void clear() {
        Arrays.fill(corners, 0, size * 4, null);
        size = 0;
        sampled = false;
    }

    void tile(int index, boolean crossing, Point a, Point b, Point c, Point d) {
        // Capacity follows the mesh's per-frame tile budget. Reuse the projected corners.
        if (size == owner.length) {
            owner = Arrays.copyOf(owner, size * 2);
            corners = Arrays.copyOf(corners, size * 8);
        }
        int base = size * 4;
        corners[base] = a;
        corners[base + 1] = b;
        corners[base + 2] = c;
        corners[base + 3] = d;
        owner[size++] = crossing ? ~index : index;
        sampled = false;
    }

    int at(double x, double y) {
        if (sampled && lastX == x && lastY == y) return result;
        lastX = x;
        lastY = y;
        sampled = true;
        result = -1;
        double best = 0;
        boolean road = false;
        for (int i = 0; i < size; i++) {
            int j = i * 4;
            Point a = corners[j], b = corners[j + 1], c = corners[j + 2], d = corners[j + 3];
            if (x < a.x() && x < b.x() && x < c.x() && x < d.x()
                    || x > a.x() && x > b.x() && x > c.x() && x > d.x()
                    || y < a.y() && y < b.y() && y < c.y() && y < d.y()
                    || y > a.y() && y > b.y() && y > c.y() && y > d.y()) continue;
            double depth = Math.max(triangle(x, y, a, b, c), triangle(x, y, a, c, d));
            if (!(depth > 0)) continue;
            boolean crossing = owner[i] < 0;
            int index = crossing ? ~owner[i] : owner[i];
            // A road can share a tile with a work area. Resolve equal depth independently of focus order.
            if (result < 0 || depth > best + 1e-10 || Math.abs(depth - best) <= 1e-10
                    && (road != crossing ? road : index < result)) {
                result = index;
                road = crossing;
                best = depth;
            }
        }
        return result;
    }

    /** Interpolate reciprocal camera depth, which is linear after perspective projection. */
    private static double triangle(double x, double y, Point a, Point b, Point c) {
        double bx = b.x() - a.x(), by = b.y() - a.y(), cx = c.x() - a.x(), cy = c.y() - a.y();
        double determinant = bx * cy - by * cx;
        if (Math.abs(determinant) < 1e-9) return 0;
        double u = ((x - a.x()) * cy - (y - a.y()) * cx) / determinant;
        double v = ((y - a.y()) * bx - (x - a.x()) * by) / determinant;
        if (u < -1e-9 || v < -1e-9 || u + v > 1 + 1e-9) return 0;
        return a.near() * (1 - u - v) + b.near() * u + c.near() * v;
    }
}
