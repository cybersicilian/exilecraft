package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.client.ZoneMesh.Point;

/** A bounded set of visible cell centres. Both map views use it for nameplates. */
final class ZoneFootprint {
    record Pin(int x, int y, int width, int height) {
        boolean fits(int w) { return width >= w + 5 && height >= 22; }
    }

    private final long[] candidates;
    private final java.util.List<Point> rim = new java.util.ArrayList<>();
    private int count;
    // Four-pixel strips conservatively enclose this plot. This also catches a narrow tile whose
    // centre was offscreen. A false positive costs a caption, never a click on a different plot.
    private static final int STRIP = 4;
    private int[] west, east;

    boolean overlaps(MapCaptions.Bounds b) {
        if (east == null) return false;
        int lo = Math.max(0, (b.y() - 1) / STRIP);
        int hi = Math.min(east.length - 1, (b.y() + b.h()) / STRIP);
        for (int i = lo; i <= hi; i++)
            if (east[i] > 0 && east[i] >= b.x() && west[i] <= b.x() + b.w()) return true;
        return false;
    }

    private void cover(Point a, Point b, Point c, Point d, int width, int height) {
        if (width < 1 || height < 1) return;
        double top = Math.min(Math.min(a.y(), b.y()), Math.min(c.y(), d.y()));
        double bottom = Math.max(Math.max(a.y(), b.y()), Math.max(c.y(), d.y()));
        double left = Math.min(Math.min(a.x(), b.x()), Math.min(c.x(), d.x()));
        double right = Math.max(Math.max(a.x(), b.x()), Math.max(c.x(), d.x()));
        if (bottom <= 0 || top >= height || right <= 0 || left >= width) return;
        if (east == null) {
            east = new int[Math.ceilDiv(height, STRIP)];
            west = new int[east.length];
            java.util.Arrays.fill(west, width);
        }
        int lo = Math.max(0, (int) top / STRIP);
        int hi = Math.min(east.length - 1, (int) bottom / STRIP);
        for (int i = lo; i <= hi; i++) {
            west[i] = Math.min(west[i], (int) left);
            east[i] = Math.max(east[i], (int) Math.ceil(right));
        }
    }

    void side(Point a, Point b) { rim.add(a); rim.add(b); }

    ZoneFootprint(int capacity) { candidates = new long[capacity]; }

    void include(Point a, Point b, Point c, Point d, boolean inner, int width, int height) {
        cover(a, b, c, d, width, height);
        double x = (a.x() + b.x() + c.x() + d.x()) * 0.25;
        double y = (a.y() + b.y() + c.y() + d.y()) * 0.25;
        if (x < 0 || x >= width || y < 0 || y >= height) return;
        candidates[count++] = (long) (int) x << 32 | (long) (int) y << 1 | (inner ? 1 : 0);
    }

    /** If the old centre falls under a panel or outside the view, choose actual land near
     * the middle of what remains. A hole, lake, or a gap between islands is never an anchor. */
    Pin pin(MapCaptions space) {
        int left = Integer.MAX_VALUE, top = left, right = -1, bottom = -1;
        for (int i = 0; i < count; i++) {
            int x = x(i), y = y(i);
            if (!space.exposed(x, y, 2)) continue;
            left = Math.min(left, x);
            right = Math.max(right, x);
            top = Math.min(top, y);
            bottom = Math.max(bottom, y);
        }
        if (right < left) return null;
        double targetX = (left + right) * .5, targetY = (top + bottom) * .5;
        int at = -1;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            int x = x(i), y = y(i);
            if (!space.exposed(x, y, 2)) continue;
            double dx = x - targetX, dy = y - targetY;
            double cost = dx * dx + dy * dy;
            if ((candidates[i] & 1) == 0) cost += 14 * 14;
            if (!space.exposed(x, y, 11)) cost += 48 * 48;
            if (cost < best) {
                best = cost;
                at = i;
            }
        }
        if (at < 0) return null;
        int x = x(at), y = y(at);
        double clear = Math.min(x - left, right - x);
        // Measure the horizontal strip the text would actually occupy, not the extent of
        // the whole area. A diamond and its bounding rectangle can have very different widths.
        for (int i = 0; i < rim.size(); i += 2) {
            Point a = rim.get(i), b = rim.get(i + 1);
            if (Math.max(a.y(), b.y()) < y - 10 || Math.min(a.y(), b.y()) > y + 10) continue;
            double x0 = a.x(), x1 = b.x();
            if (a.y() != b.y()) {
                double u = (y - 10 - a.y()) / (b.y() - a.y());
                double v = (y + 10 - a.y()) / (b.y() - a.y());
                x0 = a.x() + Math.clamp(u, 0, 1) * (b.x() - a.x());
                x1 = a.x() + Math.clamp(v, 0, 1) * (b.x() - a.x());
            }
            double gap = Math.max(x - Math.max(x0, x1), Math.min(x0, x1) - x);
            clear = Math.min(clear, Math.max(0, gap));
        }
        return new Pin(x, y, (int) (2 * clear), bottom - top);
    }

    private int x(int i) { return (int) (candidates[i] >>> 32); }
    private int y(int i) { return (int) candidates[i] >>> 1; }
}
