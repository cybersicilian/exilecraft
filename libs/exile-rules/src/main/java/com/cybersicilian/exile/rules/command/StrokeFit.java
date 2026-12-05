package com.cybersicilian.exile.rules.command;

import com.cybersicilian.exile.rules.alchemy.Vec2;
import java.util.ArrayList;
import java.util.List;

/**
 * The geometry under {@link DrawnFormation}: tidying a stroke and fitting lines, circles and one corner to it by
 * least squares. Points are ground positions with {@code x} the world x and {@code y} the world z (the same
 * {@link Vec2} the rest of the rules use for a flat plane). Pure, no randomness, so the same stroke always fits the
 * same way.
 */
final class StrokeFit {
    /** Two samples closer than this are one. */
    private static final double SAME = 1e-6;

    private StrokeFit() {
    }

    /** A line through {@code centre} along the unit {@code dir} (pointing the way the fitted points run), with the root-mean-square distance of the points from it. */
    record Line(Vec2 centre, Vec2 dir, double rms) {
        /** How far along the line, from its centre, the point's foot lies. */
        double along(Vec2 p) {
            return p.minus(centre).dot(dir);
        }

        Vec2 project(Vec2 p) {
            return centre.plus(dir.scale(along(p)));
        }
    }

    record Circle(Vec2 centre, double radius, double rms) {
    }

    /** A stroke split at {@code index} into two straight legs, with the combined root-mean-square misfit. */
    record Corner(int index, Line first, Line second, double rms) {
    }

    /** The stroke with unusable samples (null, not finite) and repeats of the previous sample dropped. */
    static List<Vec2> clean(List<Vec2> stroke) {
        List<Vec2> out = new ArrayList<>();
        if (stroke == null) return out;
        for (Vec2 p : stroke) {
            if (p == null || !Double.isFinite(p.x()) || !Double.isFinite(p.y())) continue;
            if (!out.isEmpty() && out.get(out.size() - 1).distance(p) < SAME) continue;
            out.add(p);
        }
        return out;
    }

    static double length(List<Vec2> pts) {
        double total = 0;
        for (int i = 1; i < pts.size(); i++) total += pts.get(i - 1).distance(pts.get(i));
        return total;
    }

    /** {@code m} points evenly spaced along the path's length, the first and last being the path's own ends. Needs two or more points. */
    static List<Vec2> resample(List<Vec2> pts, int m) {
        double total = length(pts);
        List<Vec2> out = new ArrayList<>(m);
        out.add(pts.get(0));
        int seg = 0;
        double segStart = 0;
        for (int i = 1; i < m - 1; i++) {
            double target = total * i / (m - 1);
            while (seg < pts.size() - 2 && segStart + pts.get(seg).distance(pts.get(seg + 1)) < target) {
                segStart += pts.get(seg).distance(pts.get(seg + 1));
                seg++;
            }
            double sl = pts.get(seg).distance(pts.get(seg + 1));
            double t = sl == 0 ? 0 : (target - segStart) / sl;
            out.add(pts.get(seg).lerp(pts.get(seg + 1), Math.min(1, Math.max(0, t))));
        }
        out.add(pts.get(pts.size() - 1));
        return out;
    }

    /** Evens out hand jitter: {@code passes} of a 1-2-1 average on every point but the two ends. */
    static List<Vec2> smooth(List<Vec2> pts, int passes) {
        List<Vec2> cur = pts;
        for (int pass = 0; pass < passes; pass++) {
            List<Vec2> next = new ArrayList<>(cur);
            for (int i = 1; i < cur.size() - 1; i++) {
                next.set(i, cur.get(i - 1).plus(cur.get(i).scale(2)).plus(cur.get(i + 1)).scale(0.25));
            }
            cur = next;
        }
        return cur;
    }

    /** Total-least-squares line through {@code p[from..to]}, running from {@code p[from]} towards {@code p[to]}. */
    static Line line(List<Vec2> p, int from, int to) {
        int n = to - from + 1;
        double cx = 0, cz = 0;
        for (int i = from; i <= to; i++) {
            cx += p.get(i).x();
            cz += p.get(i).y();
        }
        cx /= n;
        cz /= n;
        double sxx = 0, szz = 0, sxz = 0;
        for (int i = from; i <= to; i++) {
            double dx = p.get(i).x() - cx, dz = p.get(i).y() - cz;
            sxx += dx * dx;
            szz += dz * dz;
            sxz += dx * dz;
        }
        double angle = 0.5 * Math.atan2(2 * sxz, sxx - szz);
        Vec2 dir = new Vec2(Math.cos(angle), Math.sin(angle));
        double off = 0;
        for (int i = from; i <= to; i++) {
            double dx = p.get(i).x() - cx, dz = p.get(i).y() - cz;
            double d = dx * dir.y() - dz * dir.x();
            off += d * d;
        }
        if (dir.dot(p.get(to).minus(p.get(from))) < 0) dir = dir.scale(-1);
        return new Line(new Vec2(cx, cz), dir, Math.sqrt(off / n));
    }

    /** Algebraic (Kasa) least-squares circle through the points, or null when they are too nearly straight to say. */
    static Circle circle(List<Vec2> p) {
        int n = p.size();
        double mx = 0, mz = 0;
        for (Vec2 q : p) {
            mx += q.x();
            mz += q.y();
        }
        mx /= n;
        mz /= n;
        double suu = 0, svv = 0, suv = 0, suuu = 0, svvv = 0, suvv = 0, svuu = 0;
        for (Vec2 q : p) {
            double u = q.x() - mx, v = q.y() - mz;
            suu += u * u;
            svv += v * v;
            suv += u * v;
            suuu += u * u * u;
            svvv += v * v * v;
            suvv += u * v * v;
            svuu += v * u * u;
        }
        double det = suu * svv - suv * suv;
        double scale = (suu + svv) * (suu + svv);
        if (scale <= 0 || det <= 1e-9 * scale) return null;
        double a = 0.5 * (suuu + suvv), b = 0.5 * (svvv + svuu);
        double uc = (a * svv - b * suv) / det, vc = (b * suu - a * suv) / det;
        double r = Math.sqrt(uc * uc + vc * vc + (suu + svv) / n);
        Vec2 centre = new Vec2(mx + uc, mz + vc);
        double off = 0;
        for (Vec2 q : p) {
            double d = q.distance(centre) - r;
            off += d * d;
        }
        return new Circle(centre, r, Math.sqrt(off / n));
    }

    /** The split in {@code lo..hi} that leaves the two halves straightest (the first such, on a tie). */
    static Corner corner(List<Vec2> p, int lo, int hi) {
        Corner best = null;
        int last = p.size() - 1;
        for (int k = lo; k <= hi; k++) {
            Line a = line(p, 0, k), b = line(p, k, last);
            double n1 = k + 1, n2 = last - k + 1;
            double rms = Math.sqrt((n1 * a.rms() * a.rms() + n2 * b.rms() * b.rms()) / (n1 + n2));
            if (best == null || rms < best.rms()) best = new Corner(k, a, b, rms);
        }
        return best;
    }

    /** Where the two lines cross, or null when they run parallel. */
    static Vec2 cross(Line a, Line b) {
        double det = a.dir().x() * b.dir().y() - a.dir().y() * b.dir().x();
        if (Math.abs(det) < 1e-9) return null;
        Vec2 d = b.centre().minus(a.centre());
        double t = (d.x() * b.dir().y() - d.y() * b.dir().x()) / det;
        return a.centre().plus(a.dir().scale(t));
    }

    /** The signed angle, in radians, the path turns round {@code centre} from its first point to its last (more than a turn when it overlaps). */
    static double sweep(List<Vec2> pts, Vec2 centre) {
        double total = 0;
        double prev = angle(pts.get(0), centre);
        for (int i = 1; i < pts.size(); i++) {
            double a = angle(pts.get(i), centre);
            double d = a - prev;
            while (d > Math.PI) d -= 2 * Math.PI;
            while (d < -Math.PI) d += 2 * Math.PI;
            total += d;
            prev = a;
        }
        return total;
    }

    static double angle(Vec2 p, Vec2 centre) {
        return Math.atan2(p.y() - centre.y(), p.x() - centre.x());
    }

    /** The point {@code s} along the polyline from its start (clamped to the ends). */
    static Vec2 pointAt(List<Vec2> poly, double s) {
        if (s <= 0) return poly.get(0);
        double run = 0;
        for (int i = 1; i < poly.size(); i++) {
            Vec2 a = poly.get(i - 1), b = poly.get(i);
            double seg = a.distance(b);
            if (run + seg >= s) return seg == 0 ? b : a.lerp(b, (s - run) / seg);
            run += seg;
        }
        return poly.get(poly.size() - 1);
    }
}
