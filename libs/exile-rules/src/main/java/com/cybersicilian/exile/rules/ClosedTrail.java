package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.List;

/** A bounded trail sampled in the horizontal plane. A discontinuity starts a new trail. */
public final class ClosedTrail {
    public record Point(double x, double z) {
        double distance2(Point p) {
            double dx = x - p.x, dz = z - p.z;
            return dx * dx + dz * dz;
        }
    }

    public record Loop(List<Point> boundary) {
        public Loop { boundary = List.copyOf(boundary); }

        /** Odd crossings on a ray to the east. Half-open edges count a shared vertex once. */
        public boolean contains(double x, double z) {
            boolean inside = false;
            Point prev = boundary.getLast();
            for (Point p : boundary) {
                if ((p.z > z) != (prev.z > z) && x < p.x + (z - p.z) * (prev.x - p.x) / (prev.z - p.z))
                    inside = !inside;
                prev = p;
            }
            return inside;
        }
    }

    private final List<Point> path = new ArrayList<>();
    private final int limit;
    private final double spacing, close, gap, area;

    public ClosedTrail(int limit, double spacing, double close, double gap, double area) {
        if (limit < 4 || spacing <= 0 || close < spacing || gap <= close || area <= 0)
            throw new IllegalArgumentException("Invalid trail bounds");
        this.limit = limit;
        this.spacing = spacing * spacing;
        this.close = close * close;
        this.gap = gap * gap;
        this.area = area;
    }

    /** Return a loop once on closure. Keep the closing point as the start of the next trail. */
    public Loop visit(double x, double z) {
        Point next = new Point(x, z);
        if (!path.isEmpty()) {
            double step = next.distance2(path.getLast());
            if (step < spacing) return null;
            if (step > gap) path.clear();
        }
        if (path.size() == limit) path.removeFirst();
        path.add(next);
        double twiceArea = 0;
        for (int i = path.size() - 2; i >= 0; i--) {
            Point a = path.get(i), b = path.get(i + 1);
            twiceArea += (a.x - x) * (b.z - z) - (b.x - x) * (a.z - z);
            if (a.distance2(next) <= close && Math.abs(twiceArea) >= 2 * area) {
                Loop loop = new Loop(path.subList(i, path.size()));
                path.clear();
                path.add(next);
                return loop;
            }
        }
        return null;
    }
}
