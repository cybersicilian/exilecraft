package com.cybersicilian.exile_command.client;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.IdentityHashMap;

/**
 * A frame of ground polygons in GUI pixels. All plots use the very same projected vertex at a
 * shared corner. Paint washes first, then the dark casing of every edge, then its two inner rails.
 */
final class ZoneMesh {
    record Point(double x, double y, double near) {
        Point(double x, double y) { this(x, y, 1); }
    }
    @FunctionalInterface interface Project { Point at(int x, int z); }
    @FunctionalInterface interface Quads {
        void put(double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy, int argb);
    }
    private record Rail(Point a, Point b, int color, boolean focus, boolean paused, int step) {}
    private static final int MAX_EDGES = 6000, MAX_TILES = 16384;
    private final int width, height;
    private final double pen;
    private final Project projection;
    private final Quads quads;
    private final Long2ObjectOpenHashMap<Point> vertices = new Long2ObjectOpenHashMap<>();
    private final IdentityHashMap<ZoneShape, ZoneFootprint> visible = new IdentityHashMap<>();
    private final List<Rail> rails = new ArrayList<>();
    private int tiles, edges;
    private ZonePick surface;
    private int index;
    private boolean crossing;

    /** Context only during placement. No picking surface, fill, hatch, name or glow over the active plan. */
    void guide(ZoneShape plot,boolean paused) {
        if (edges+plot.sides().size()>MAX_EDGES) return;
        edges+=plot.sides().size();
        for (var e:plot.sides()) {
            if (paused && ((e.x()+e.z())&1)==1) continue;
            var a=corner(e.x(),e.z());
            var b=corner(e.x()+e.dx(),e.z()+e.dz());
            if(a==null || b==null || !visible(a,b)) continue;
            line(a,b,-.8,1.5,.4,0x78121917);
            line(a,b,.12,1.05,.3,alpha(plot.mark().color(),134));
        }
    }

    void district(ZoneShape plot, boolean focus, boolean paused, boolean quiet, ZonePick target, int at, boolean road) {
        surface = target;
        index = at;
        crossing = road;
        add(plot, focus, paused, quiet);
        surface = null; // A preview cannot become a selectable order.
    }

    ZoneMesh(int width, int height, Project projection, Quads quads) {
        this(width, height, projection, quads, 1);
    }

    ZoneMesh(int width, int height, Project projection, Quads quads, double pen) {
        this.pen = Math.clamp(pen, .25, 1);
        this.width = width;
        this.height = height;
        this.projection = projection;
        this.quads = quads;
    }

    private Point corner(int x, int z) {
        long key = (long) x << 32 | z & 0xffffffffL;
        Point p = vertices.get(key);
        if (p == null && !vertices.containsKey(key)) {
            p = projection.at(x, z);
            if (p != null && (!Double.isFinite(p.x) || !Double.isFinite(p.y))) p = null;
            vertices.put(key, p);
        }
        return p;
    }

    Point centre(int x, int z) {
        var a = corner(x, z);
        var b = corner(x + 1, z + 1);
        return a == null || b == null ? null : new Point((a.x + b.x) / 2, (a.y + b.y) / 2);
    }

    boolean clearFor(ZoneShape plot, MapCaptions.Bounds b) {
        var own = visible.get(plot);
        for (var other : visible.values()) if (other != own && other.overlaps(b)) return false;
        return true;
    }

    ZoneFootprint.Pin pin(ZoneShape plot, MapCaptions space) {
        var positions = visible.get(plot);
        return positions == null ? null : positions.pin(space);
    }

    /** Budget whole plots, focused first. Never show a half-drawn area as a real border. */
    void add(ZoneShape plot, boolean focus, boolean paused, boolean quiet) {
        if (plot.cells().isEmpty() || edges + plot.sides().size() > MAX_EDGES) return;
        edges += plot.sides().size();
        int tint = plot.mark().color();
        if (tiles + plot.cells().size() <= MAX_TILES) {
            tiles += plot.cells().size();
            int wash = alpha(tint, focus ? 73 : quiet ? 22 : paused ? 24 : 53);
            var land = new ZoneFootprint(plot.cells().size());
            visible.put(plot, land);
            plot.cells().forEach((x, z) -> wash(plot, land, x, z, wash, !paused && !quiet));
        }
        var footprint = visible.get(plot);
        for (var e : plot.sides()) {
            var a = corner(e.x(), e.z());
            var b = corner(e.x() + e.dx(), e.z() + e.dz());
            if (a != null && b != null && visible(a, b)) {
                if (footprint != null) footprint.side(a, b);
                rails.add(new Rail(a, b, alpha(tint, quiet ? 176 : 255), focus, paused, e.x() + e.z()));
            }
        }
    }

    /** A diagonal hatch in the rejected part of a drag separates it from a paused district. */
    void hatch(ZoneShape plot) {
        if (plot.cells().isEmpty()) return;
        plot.cells().forEach((x, z) -> {
            if (plot.cells().size() > 4 && ((x + z) & 3) != 0) return;
            var a = corner(x, z + 1);
            var b = corner(x + 1, z);
            if (a == null || b == null || !visible(a, b)) return;
            line(a, b, -0.95, 0.95, 0.15, 0xB0121419);
            line(a, b, -0.43, 0.43, 0, 0xCCFFD0AC);
        });
    }

    private static int alpha(int color, int a) { return a << 24 | color & 0xFFFFFF; }

    private boolean visible(Point a, Point b) {
        return !(Math.max(a.x, b.x) < -4 || Math.max(a.y, b.y) < -4
                || Math.min(a.x, b.x) > width + 4 || Math.min(a.y, b.y) > height + 4);
    }

    private void wash(ZoneShape plot, ZoneFootprint land, int x, int z, int color, boolean marked) {
        var a = corner(x, z);
        var b = corner(x + 1, z);
        var c = corner(x + 1, z + 1);
        var d = corner(x, z + 1);
        if (a == null || b == null || c == null || d == null) return;
        if (!visible(a, c) && !visible(b, d) && !visible(a, b) && !visible(c, d)) return;
        // A surface facing away from the camera folds back over the tiles in front of it.
        double area = ((c.x - a.x) * (d.y - b.y) - (c.y - a.y) * (d.x - b.x)) * 0.5;
        if (area <= .01) return;
        quads.put(a.x, a.y, d.x, d.y, c.x, c.y, b.x, b.y, color);
        if (surface != null) surface.tile(index, crossing, a, b, c, d);
        var cells = plot.cells();
        boolean inner = cells.contains(x - 1, z) && cells.contains(x + 1, z)
                && cells.contains(x, z - 1) && cells.contains(x, z + 1);
        land.include(a, b, c, d, inner, width, height);
        if (inner && marked && area >= 16) stipple(plot.mark(), x, z, a, c, area);
    }

    /** Stagger the same seal on plots large enough for its silhouette. A world-locked pattern
     * follows the camera without crawling over the terrain or implying a different job state. */
    private void stipple(ZoneMark mark, int x, int z, Point a, Point c, double area) {
        int spacing = area >= 576 ? 2 : area >= 144 ? 4 : area >= 36 ? 8 : 16;
        if (Math.floorMod(z, spacing) != 0 || Math.floorMod(x + (z & spacing) / 2, spacing) != 0) return;
        int cx = (int) Math.round((a.x + c.x) / 2), cy = (int) Math.round((a.y + c.y) / 2);
        ZoneMark.Rect brush = (l, t, r, b, ink) -> quads.put(l, t, l, b, r, b, r, t, ink);
        mark.symbol(brush, cx, cy + 1, 0x99100C08);
        mark.symbol(brush, cx, cy, alpha(mark.color(), 166));
    }

    void finish() {
        for (var r : rails) {
            if (!r.paused) line(r.a, r.b, 2.1, r.focus ? 7 : 5, 0,
                    alpha(r.color, r.focus ? 106 : r.color >>> 24 < 255 ? 36 : 68));
        }
        for (var r : rails) line(r.a, r.b, -2.75, r.focus ? 3.9 : 2.75, 1.05, ZoneMark.INK);
        for (var r : rails) if (!r.focus) stripe(r);
        for (var r : rails) if (r.focus) stripe(r);
        // A brush is a separate pass over the same terrain. Do not redraw the town beneath it.
        rails.clear();
        tiles = edges = 0;
    }

    private void stripe(Rail r) {
        double length = Math.hypot(r.b.x - r.a.x, r.b.y - r.a.y);
        if (!r.paused) {
            highlight(r.a, r.b, r, 0.52);
        } else if (length < 4) {
            if ((r.step & 1) == 0) highlight(r.a, r.b, r, 0.05);
        } else {
            // Bound work even when a segment passes just in front of the eye.
            int n = Math.clamp((int) Math.round(length / 9), 1, 64);
            for (int i = 0; i < n; i++) {
                var start = along(r.a, r.b, (i + 0.16) / n);
                var end = along(r.a, r.b, (i + 0.84) / n);
                highlight(start, end, r, 0);
            }
        }
    }

    private void highlight(Point a, Point b, Rail rail, double cap) {
        line(a, b, 0.52, rail.focus ? 3.12 : 2.10, cap, rail.color);
        if (rail.focus) line(a, b, 2.05, 3.12, cap, 0xFFFFFADE);
    }

    private static Point along(Point a, Point b, double f) {
        return new Point(a.x + f * (b.x - a.x), a.y + f * (b.y - a.y));
    }

    /** Continuous preview for a newly drawn box or road. Its colour never covers the keyline. */
    void preview(Point a, Point b, int color) {
        if (a == null || b == null || !visible(a, b)) return;
        line(a, b, -2, 2, 1.2, ZoneMark.INK);
        line(a, b, -1, 1, 0.8, color);
    }

    private void line(Point a, Point b, double lo, double hi, double cap, int color) {
        double dx = b.x - a.x, dy = b.y - a.y, len = Math.hypot(dx, dy);
        if (len < 0.01 || !Double.isFinite(len)) return;
        lo *= pen;
        hi *= pen;
        cap *= pen;
        double u = dx / len, v = dy / len;
        double x = a.x - u * cap, y = a.y - v * cap, x1 = b.x + u * cap, y1 = b.y + v * cap;
        quads.put(x - v * lo, y + u * lo, x - v * hi, y + u * hi,
                x1 - v * hi, y1 + u * hi, x1 - v * lo, y1 + u * lo, color);
    }
}
