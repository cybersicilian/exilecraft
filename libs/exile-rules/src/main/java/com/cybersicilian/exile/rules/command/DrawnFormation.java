package com.cybersicilian.exile.rules.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * A formation drawn freehand in the Command Post's view and snapped to a clean shape (#2366; Ian, 2026-12-05: "freeform
 * draw formations and have it reconcile into shapes"). The strokes are ground positions (x, z in blocks). One stroke
 * reconciles to a {@link Kind#LINE}, an {@link Kind#ARC}, a {@link Kind#RING} (a closed, roundish stroke), a
 * {@link Kind#WEDGE} (two straight legs meeting at one sharp corner); two parallel straight strokes make a
 * {@link Kind#COLUMN}; anything else stays {@link Kind#FREEHAND}, smoothed.
 *
 * <p>{@link #slots} spreads n units evenly along the shape, never closer than the spacing a move's square uses (a ring
 * too small for the squad grows; a line too short runs on past its ends). A ring's units face outward; a wedge's face
 * its point; an arc's face its outer side; a line's, column's or freehand path's face the stroke's right-hand normal,
 * which is away from the viewer for a stroke drawn left to right. {@link #assign} gives each unit a slot by least total
 * travel, greedily (nearest unit and slot first), which is near enough at a squad's size.
 */
public final class DrawnFormation {
    private DrawnFormation() {
    }

    /** A ground point, in blocks. */
    public record P(double x, double z) {
        double dist(P o) { return Math.hypot(x - o.x, z - o.z); }

        P minus(P o) { return new P(x - o.x, z - o.z); }

        P plus(P o) { return new P(x + o.x, z + o.z); }

        P times(double k) { return new P(x * k, z * k); }

        double len() { return Math.hypot(x, z); }

        P unit() {
            double l = len();
            return l < 1e-9 ? new P(0, -1) : new P(x / l, z / l);
        }
    }

    public enum Kind { LINE, ARC, RING, WEDGE, COLUMN, FREEHAND }

    /**
     * A reconciled shape: its kind, the polylines that make it (a ring: one closed loop; a column: two lines), and for
     * a ring or an arc the circle's centre and radius (0 otherwise).
     */
    public record Shape(Kind kind, List<List<P>> paths, P centre, double radius) {
        public Shape {
            paths = paths.stream().map(List::copyOf).toList();
        }
    }

    /** Where one unit stands and the way it faces (a unit vector). */
    public record Slot(double x, double z, double faceX, double faceZ) {
        P at() { return new P(x, z); }
    }

    /** Points nearer than this to the last kept one are dropped from a stroke. */
    static final double MIN_STEP = 0.25;
    /** A stroke shorter than this is no shape. */
    static final double MIN_LENGTH = 1.5;
    /** Straight: no point further from the chord than this share of its length. */
    static final double STRAIGHT = 0.1;
    /** An arc: points off the circle through its ends and middle by at most this share of the radius, on average. */
    static final double ROUND = 0.07;
    /** A ring: the radii vary by at most this share of their mean. */
    static final double RING_SPREAD = 0.3;
    /** Closed: the ends meet within this share of the length (or a block and a half). */
    static final double CLOSED = 0.2;
    /** Parallel: the two lines' directions agree to this cosine. */
    static final double PARALLEL = 0.9;
    /** An arc bends through at least this many radians (about 30 degrees). */
    static final double MIN_SWEEP = 0.5;
    private static final int ARC_POINTS = 32;

    /** Reconciles the strokes drawn for one order. */
    public static Shape reconcile(List<List<P>> strokes) {
        List<Shape> each = new ArrayList<>();
        for (List<P> s : strokes) {
            List<P> clean = clean(s);
            if (length(clean) >= MIN_LENGTH) each.add(one(clean));
        }
        if (each.isEmpty()) {
            P at = strokes.stream().flatMap(List::stream).findFirst().orElse(new P(0, 0));
            return new Shape(Kind.FREEHAND, List.of(List.of(at)), at, 0);
        }
        if (each.size() == 1) return each.get(0);
        if (each.size() == 2 && each.get(0).kind() == Kind.LINE && each.get(1).kind() == Kind.LINE) {
            List<P> a = each.get(0).paths().get(0), b = each.get(1).paths().get(0);
            P da = a.get(1).minus(a.get(0)).unit(), db = b.get(1).minus(b.get(0)).unit();
            double cos = da.x() * db.x() + da.z() * db.z();
            if (Math.abs(cos) >= PARALLEL) {
                if (cos < 0) b = List.of(b.get(1), b.get(0));   // both run the same way
                P mid = mid(a).plus(mid(b)).times(0.5);
                return new Shape(Kind.COLUMN, List.of(a, b), mid, 0);
            }
        }
        List<List<P>> paths = new ArrayList<>();
        for (Shape s : each) paths.addAll(s.paths());
        return new Shape(Kind.FREEHAND, paths, centroid(paths.stream().flatMap(List::stream).toList()), 0);
    }

    /** One clean stroke. */
    static Shape one(List<P> s) {
        P a = s.get(0), b = s.get(s.size() - 1);
        double length = length(s);
        if (a.dist(b) <= Math.max(1.5, CLOSED * length) && length >= 6) {
            P c = centroid(s);
            double[] r = s.stream().mapToDouble(p -> p.dist(c)).toArray();
            double mean = Arrays.stream(r).average().orElse(0);
            double sd = Math.sqrt(Arrays.stream(r).map(x -> (x - mean) * (x - mean)).average().orElse(0));
            if (mean > 0 && sd / mean <= RING_SPREAD) return new Shape(Kind.RING, List.of(circle(c, mean, angle(a.minus(c)), 2 * Math.PI)), c, mean);
            return new Shape(Kind.FREEHAND, List.of(smooth(s)), c, 0);
        }
        double chord = a.dist(b);
        if (chord > 0 && deviation(s, a, b) <= STRAIGHT * chord) return new Shape(Kind.LINE, List.of(List.of(a, b)), mid(List.of(a, b)), 0);
        P m = at(s, length / 2);
        P c = circumcentre(a, m, b);
        if (c != null) {
            double r = c.dist(a);
            double off = s.stream().mapToDouble(p -> Math.abs(p.dist(c) - r)).average().orElse(1) / r;
            double from = angle(a.minus(c)), to = angle(b.minus(c)), via = angle(m.minus(c));
            double sweep = sweep(from, to, via);
            // a bend worth the name: a near-straight wiggle fits a huge circle closely over a sliver of it
            if (off <= ROUND && Math.abs(sweep) >= MIN_SWEEP) return new Shape(Kind.ARC, List.of(circle(c, r, from, sweep)), c, r);
        }
        int k = farthest(s, a, b);
        List<P> left = s.subList(0, k + 1), right = s.subList(k, s.size());
        P corner = s.get(k);
        double l1 = length(left), l2 = length(right);
        if (l1 >= 0.2 * length && l2 >= 0.2 * length && deviation(left, a, corner) <= 1.2 * STRAIGHT * a.dist(corner)
                && deviation(right, corner, b) <= 1.2 * STRAIGHT * corner.dist(b)) {
            P u = a.minus(corner).unit(), v = b.minus(corner).unit();
            double deg = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, u.x() * v.x() + u.z() * v.z()))));
            if (deg >= 20 && deg <= 150) return new Shape(Kind.WEDGE, List.of(List.of(a, corner, b)), corner, 0);
        }
        return new Shape(Kind.FREEHAND, List.of(smooth(s)), centroid(s), 0);
    }

    // ---- slots -----------------------------------------------------------------------------------------------------

    /** {@code n} slots along the shape, evenly spaced and at least {@code spacing} apart. */
    public static List<Slot> slots(Shape shape, int n, double spacing) {
        if (n <= 0) return List.of();
        if (shape.kind() == Kind.RING) {
            double r = Math.max(shape.radius(), n * spacing / (2 * Math.PI));
            P first = shape.paths().get(0).get(0);
            double start = angle(first.minus(shape.centre()));
            List<Slot> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                double t = start + 2 * Math.PI * i / n, cx = Math.cos(t), cz = Math.sin(t);
                out.add(new Slot(shape.centre().x() + r * cx, shape.centre().z() + r * cz, cx, cz));
            }
            return out;
        }
        List<List<P>> paths = shape.paths();
        int[] counts = share(paths, n, shape.kind() == Kind.COLUMN);
        List<Slot> out = new ArrayList<>(n);
        for (int i = 0; i < paths.size(); i++) along(shape, paths.get(i), counts[i], spacing, out);
        return out;
    }

    /** How many units each path takes: a column's two lines evenly, any other paths by their length. */
    static int[] share(List<List<P>> paths, int n, boolean even) {
        int[] out = new int[paths.size()];
        double[] w = new double[paths.size()];
        double total = 0;
        for (int i = 0; i < w.length; i++) total += w[i] = even ? 1 : Math.max(1e-6, length(paths.get(i)));
        int given = 0;
        Integer[] order = new Integer[w.length];
        double[] rest = new double[w.length];
        for (int i = 0; i < w.length; i++) {
            double exact = n * w[i] / total;
            out[i] = (int) Math.floor(exact);
            rest[i] = exact - out[i];
            given += out[i];
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingDouble((Integer i) -> -rest[i]).thenComparingInt(i -> i));
        for (int k = 0; given < n; k = (k + 1) % order.length, given++) out[order[k]]++;
        return out;
    }

    /** {@code k} slots centred along one path, spread over it but no closer than {@code spacing}. */
    private static void along(Shape shape, List<P> path, int k, double spacing, List<Slot> out) {
        if (k <= 0) return;
        double length = length(path);
        double step = k == 1 ? 0 : Math.max(spacing, length / (k - 1));
        for (int i = 0; i < k; i++) {
            double s = length / 2 + (i - (k - 1) / 2.0) * step;
            P p = at(path, s), t = tangent(path, s);
            P face = switch (shape.kind()) {
                case ARC -> p.minus(shape.centre()).unit();
                case WEDGE -> shape.centre().minus(mid(List.of(path.get(0), path.get(path.size() - 1)))).unit();
                default -> new P(t.z(), -t.x());   // right-hand normal: drawn east, faces north
            };
            out.add(new Slot(p.x(), p.z(), face.x(), face.z()));
        }
    }

    /**
     * For each unit (by index), the index of its slot: the nearest free pair first, until every unit has one. Units and
     * slots must be as many.
     */
    public static int[] assign(List<P> units, List<Slot> slots) {
        if (units.size() != slots.size()) throw new IllegalArgumentException("one slot per unit");
        int n = units.size();
        Integer[] pairs = new Integer[n * n];
        double[] d = new double[n * n];
        for (int u = 0; u < n; u++) {
            for (int s = 0; s < n; s++) {
                d[u * n + s] = units.get(u).dist(slots.get(s).at());
                pairs[u * n + s] = u * n + s;
            }
        }
        Arrays.sort(pairs, Comparator.comparingDouble((Integer i) -> d[i]).thenComparingInt(i -> i));
        int[] out = new int[n];
        Arrays.fill(out, -1);
        boolean[] taken = new boolean[n];
        int left = n;
        for (int i = 0; i < pairs.length && left > 0; i++) {
            int u = pairs[i] / n, s = pairs[i] % n;
            if (out[u] >= 0 || taken[s]) continue;
            out[u] = s;
            taken[s] = true;
            left--;
        }
        return out;
    }

    // ---- geometry --------------------------------------------------------------------------------------------------

    static List<P> clean(List<P> s) {
        List<P> out = new ArrayList<>();
        for (P p : s) if (out.isEmpty() || p.dist(out.get(out.size() - 1)) >= MIN_STEP) out.add(p);
        if (s.size() > 1 && out.size() == 1) out.add(s.get(s.size() - 1));
        return out;
    }

    static double length(List<P> s) {
        double l = 0;
        for (int i = 1; i < s.size(); i++) l += s.get(i).dist(s.get(i - 1));
        return l;
    }

    /** The point {@code at} blocks along the path; before its start or past its end, on along the end segment. */
    static P at(List<P> s, double at) {
        if (s.size() == 1) return s.get(0);
        if (at <= 0) return s.get(0).plus(s.get(1).minus(s.get(0)).unit().times(at));
        double walked = 0;
        for (int i = 1; i < s.size(); i++) {
            double seg = s.get(i).dist(s.get(i - 1));
            if (walked + seg >= at && seg > 0) return s.get(i - 1).plus(s.get(i).minus(s.get(i - 1)).times((at - walked) / seg));
            walked += seg;
        }
        P last = s.get(s.size() - 1), before = s.get(s.size() - 2);
        return last.plus(last.minus(before).unit().times(at - walked));
    }

    /** The path's direction {@code at} blocks along it. */
    static P tangent(List<P> s, double at) {
        if (s.size() == 1) return new P(1, 0);
        double walked = 0;
        for (int i = 1; i < s.size(); i++) {
            double seg = s.get(i).dist(s.get(i - 1));
            if (walked + seg >= at && seg > 0) return s.get(i).minus(s.get(i - 1)).unit();
            walked += seg;
        }
        return s.get(s.size() - 1).minus(s.get(s.size() - 2)).unit();
    }

    private static P mid(List<P> s) { return at(s, length(s) / 2); }

    static P centroid(List<P> s) {
        double x = 0, z = 0;
        for (P p : s) {
            x += p.x();
            z += p.z();
        }
        return new P(x / Math.max(1, s.size()), z / Math.max(1, s.size()));
    }

    /** The farthest any point lies from the line through a and b. */
    static double deviation(List<P> s, P a, P b) {
        return s.isEmpty() ? 0 : s.stream().mapToDouble(p -> offLine(p, a, b)).max().orElse(0);
    }

    private static int farthest(List<P> s, P a, P b) {
        int best = 0;
        for (int i = 1; i < s.size(); i++) if (offLine(s.get(i), a, b) > offLine(s.get(best), a, b)) best = i;
        return best;
    }

    private static double offLine(P p, P a, P b) {
        P ab = b.minus(a);
        double l = ab.len();
        if (l < 1e-9) return p.dist(a);
        return Math.abs(ab.x() * (p.z() - a.z()) - ab.z() * (p.x() - a.x())) / l;
    }

    /** The centre of the circle through three points, or null when they lie on a line. */
    static P circumcentre(P a, P b, P c) {
        double d = 2 * (a.x() * (b.z() - c.z()) + b.x() * (c.z() - a.z()) + c.x() * (a.z() - b.z()));
        if (Math.abs(d) < 1e-9) return null;
        double a2 = a.x() * a.x() + a.z() * a.z(), b2 = b.x() * b.x() + b.z() * b.z(), c2 = c.x() * c.x() + c.z() * c.z();
        return new P((a2 * (b.z() - c.z()) + b2 * (c.z() - a.z()) + c2 * (a.z() - b.z())) / d,
                (a2 * (c.x() - b.x()) + b2 * (a.x() - c.x()) + c2 * (b.x() - a.x())) / d);
    }

    private static double angle(P v) { return Math.atan2(v.z(), v.x()); }

    /** The signed sweep from {@code from} to {@code to} that passes {@code via}. */
    private static double sweep(double from, double to, double via) {
        double ccw = norm(to - from), toVia = norm(via - from);
        return toVia <= ccw ? ccw : ccw - 2 * Math.PI;
    }

    private static double norm(double a) {
        double t = a % (2 * Math.PI);
        return t < 0 ? t + 2 * Math.PI : t;
    }

    private static List<P> circle(P c, double r, double from, double sweep) {
        List<P> out = new ArrayList<>(ARC_POINTS + 1);
        for (int i = 0; i <= ARC_POINTS; i++) {
            double t = from + sweep * i / ARC_POINTS;
            out.add(new P(c.x() + r * Math.cos(t), c.z() + r * Math.sin(t)));
        }
        return out;
    }

    /** A freehand path with its jitter smoothed: each point the mean of its neighbours within two. */
    static List<P> smooth(List<P> s) {
        List<P> out = new ArrayList<>(s.size());
        for (int i = 0; i < s.size(); i++) {
            if (i == 0 || i == s.size() - 1) {
                out.add(s.get(i));
                continue;
            }
            int lo = Math.max(0, i - 2), hi = Math.min(s.size() - 1, i + 2);
            out.add(centroid(s.subList(lo, hi + 1)));
        }
        return out;
    }
}
