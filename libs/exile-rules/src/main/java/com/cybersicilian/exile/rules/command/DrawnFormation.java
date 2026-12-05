package com.cybersicilian.exile.rules.command;

import com.cybersicilian.exile.rules.alchemy.Vec2;
import com.cybersicilian.exile.rules.command.StrokeFit.Circle;
import com.cybersicilian.exile.rules.command.StrokeFit.Corner;
import com.cybersicilian.exile.rules.command.StrokeFit.Line;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * A formation drawn freehand (Exile Command, #2366; docs/plans/command-post-rts.md §9, call 6): the commander drags a
 * stroke over the ground and it snaps to a clean shape with one slot per unit. This is the rules half: it turns a
 * stroke of ground positions into a {@link Shape}, its outline (for the ghost the client draws) and the slots, and
 * matches units to slots by short travel. The client arming, drawing and the move packet are separate.
 *
 * <p>Positions are {@link Vec2} on the ground plane: {@code x} is the world x and {@code y} the world z. Nothing here
 * is random and nothing is kept between calls, so one stroke always gives the same answer.
 *
 * <p>What a stroke is read as, first match wins:
 * <ul>
 * <li>{@link Shape#RING}: it closes on itself and runs round a circle (a full turn or near it).</li>
 * <li>{@link Shape#LINE}: it is straight from end to end.</li>
 * <li>{@link Shape#WEDGE} (a chevron) or {@link Shape#COLUMN}: it is two straight legs with one corner. A corner
 *     that opens out is a wedge; a stroke that goes out and doubles back alongside itself is a column of two files.</li>
 * <li>{@link Shape#ARC}: it runs round part of a circle.</li>
 * <li>{@link Shape#FREEHAND}: anything else, kept as the stroke drew it, smoothed.</li>
 * <li>{@link Shape#NONE}: too few points or too short to mean anything. The caller keeps the square a plain move
 *     spreads into ({@code Formation.slots} in Exile Command).</li>
 * </ul>
 *
 * <p>The slots spread evenly over the whole drawn shape, never closer than {@link #SPACING} blocks (the square's
 * spacing): a shape drawn too small for its units is grown about its middle until they fit. Each unit faces the left of
 * the way the stroke runs (a line drawn west to east faces north); in a ring it faces outward from the centre, and a
 * column faces the way its files run.
 */
public final class DrawnFormation {
    /** Blocks between neighbouring slots at the closest; the same as the square a move spreads into. */
    public static final double SPACING = 2.0;
    /** Fewest distinct points that can be read as a shape. */
    public static final int MIN_POINTS = 3;
    /** Shortest stroke, in blocks, that can be read as a shape. */
    public static final double MIN_LENGTH = 2.0;

    /** What a stroke snapped to. */
    public enum Shape { NONE, LINE, ARC, RING, WEDGE, COLUMN, FREEHAND }

    /** One place to stand: where, and the unit direction to face. */
    public record Slot(Vec2 at, Vec2 facing) {
    }

    /**
     * The reconciled stroke: its shape, the outline where the units stand (a polyline for the ghost; a ring's
     * outline ends where it starts; a column's is its two files' ends), and one slot per unit asked for. {@code NONE}
     * has neither outline nor slots; asking for no units gives the outline alone.
     */
    public record Result(Shape shape, List<Vec2> outline, List<Slot> slots) {
        public Result {
            outline = List.copyOf(outline);
            slots = List.copyOf(slots);
        }

        /** True unless the stroke was unreadable, so the caller should use its own square instead. */
        public boolean recognised() {
            return shape != Shape.NONE;
        }
    }

    private static final Result NOTHING = new Result(Shape.NONE, List.of(), List.of());

    private static final int SAMPLES = 64;
    private static final int SMOOTHING = 3;
    private static final int ARC_STEP_DEGREES = 5;
    /** A ring's ends may be this fraction of the stroke's length apart. */
    private static final double CLOSED_GAP = 0.25;
    /** A ring's fit may stray this fraction of its radius. */
    private static final double RING_FIT = 0.12;
    private static final double RING_SWEEP = Math.toRadians(300);
    /** A line's, an arc's or a corner's fit may stray this fraction of the stroke's length. */
    private static final double LINE_FIT = 0.025, ARC_FIT = 0.03, CORNER_FIT = 0.03;
    /** A line must run end to end: its ends this fraction of its length apart at least. */
    private static final double STRAIGHT = 0.8;
    private static final double ARC_MIN_SWEEP = Math.toRadians(30), ARC_MAX_SWEEP = Math.toRadians(300);
    /** Where along the stroke a corner may fall, as fractions of its length. */
    private static final double CORNER_FROM = 0.2, CORNER_TO = 0.8;
    /** The corner's inside angle: a wedge is wider than {@code COLUMN_ANGLE} and no wider than {@code WEDGE_ANGLE}. */
    private static final double COLUMN_ANGLE = Math.toRadians(20), WEDGE_ANGLE = Math.toRadians(140);
    /** A column's legs: the shorter must be at least this fraction of the longer. */
    private static final double COLUMN_LEGS = 0.5;
    /** A corner beats a circle only when it fits this much better. */
    private static final double CORNER_BEATS_ARC = 0.7;

    private DrawnFormation() {
    }

    /**
     * Reads {@code stroke} as a shape and places {@code units} slots on it. A null, short or zero-length stroke gives
     * {@link Shape#NONE}; units below zero count as none.
     */
    public static Result reconcile(List<Vec2> stroke, int units) {
        List<Vec2> raw = StrokeFit.clean(stroke);
        if (raw.size() < MIN_POINTS || StrokeFit.length(raw) < MIN_LENGTH) return NOTHING;
        List<Vec2> pts = StrokeFit.smooth(StrokeFit.resample(raw, SAMPLES), SMOOTHING);
        double len = StrokeFit.length(pts);
        int n = Math.max(units, 0);

        Result ring = ring(pts, len, n);
        if (ring != null) return ring;
        Result line = line(pts, len, n);
        if (line != null) return line;
        Circle circle = StrokeFit.circle(pts);
        boolean arcOk = circle != null && circle.rms() <= ARC_FIT * len && arcSweep(pts, circle);
        Corner corner = StrokeFit.corner(pts, (int) Math.ceil(CORNER_FROM * (SAMPLES - 1)), (int) (CORNER_TO * (SAMPLES - 1)));
        if (corner.rms() <= CORNER_FIT * len && (!arcOk || corner.rms() < CORNER_BEATS_ARC * circle.rms())) {
            Result legs = legs(pts, len, n, corner);
            if (legs != null) return legs;
        }
        if (arcOk) return arc(pts, n, circle);
        return open(Shape.FREEHAND, pts, n);
    }

    /**
     * Matches units to slots by least travel: nearest unit-and-slot pair first, then any two units' slots swapped while
     * that shortens the total. Returns, for each unit, the index of its slot. Ties go to the lower unit then slot, so
     * the answer is always the same.
     */
    public static int[] assign(List<Vec2> units, List<Slot> slots) {
        int n = units.size();
        if (slots.size() != n) throw new IllegalArgumentException("one slot per unit");
        record Pair(double d, int unit, int slot) {
        }
        List<Pair> pairs = new ArrayList<>(n * n);
        for (int u = 0; u < n; u++) for (int s = 0; s < n; s++) pairs.add(new Pair(units.get(u).distance(slots.get(s).at()), u, s));
        pairs.sort(Comparator.comparingDouble(Pair::d).thenComparingInt(Pair::unit).thenComparingInt(Pair::slot));
        int[] out = new int[n];
        Arrays.fill(out, -1);
        boolean[] taken = new boolean[n];
        for (Pair p : pairs) {
            if (out[p.unit()] >= 0 || taken[p.slot()]) continue;
            out[p.unit()] = p.slot();
            taken[p.slot()] = true;
        }
        for (boolean swapped = true; swapped; ) {
            swapped = false;
            for (int a = 0; a < n; a++) {
                for (int b = a + 1; b < n; b++) {
                    double now = units.get(a).distance(slots.get(out[a]).at()) + units.get(b).distance(slots.get(out[b]).at());
                    double then = units.get(a).distance(slots.get(out[b]).at()) + units.get(b).distance(slots.get(out[a]).at());
                    if (then < now - 1e-9) {
                        int t = out[a];
                        out[a] = out[b];
                        out[b] = t;
                        swapped = true;
                    }
                }
            }
        }
        return out;
    }

    // --- shapes ---

    private static Result ring(List<Vec2> pts, double len, int n) {
        if (pts.get(0).distance(pts.get(pts.size() - 1)) > CLOSED_GAP * len) return null;
        Circle c = StrokeFit.circle(pts);
        if (c == null || c.rms() > RING_FIT * c.radius()) return null;
        double sweep = StrokeFit.sweep(pts, c.centre());
        if (Math.abs(sweep) < RING_SWEEP) return null;
        double r = c.radius();
        if (n >= 2) r = Math.max(r, SPACING / (2 * Math.sin(Math.PI / n)));
        double a0 = StrokeFit.angle(pts.get(0), c.centre());
        double dir = Math.signum(sweep);
        List<Vec2> outline = new ArrayList<>();
        int steps = (int) Math.ceil(2 * Math.PI / Math.toRadians(ARC_STEP_DEGREES));
        for (int i = 0; i < steps; i++) outline.add(onCircle(c.centre(), r, a0 + dir * 2 * Math.PI * i / steps));
        outline.add(outline.get(0));
        List<Slot> slots = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double a = a0 + dir * 2 * Math.PI * i / n;
            slots.add(new Slot(n == 1 ? c.centre() : onCircle(c.centre(), r, a), new Vec2(Math.cos(a), Math.sin(a))));
        }
        return new Result(Shape.RING, outline, slots);
    }

    private static Result line(List<Vec2> pts, double len, int n) {
        Line l = StrokeFit.line(pts, 0, pts.size() - 1);
        if (l.rms() > LINE_FIT * len || pts.get(0).distance(pts.get(pts.size() - 1)) < STRAIGHT * len) return null;
        return open(Shape.LINE, List.of(l.project(pts.get(0)), l.project(pts.get(pts.size() - 1))), n);
    }

    private static boolean arcSweep(List<Vec2> pts, Circle c) {
        double sweep = Math.abs(StrokeFit.sweep(pts, c.centre()));
        return sweep >= ARC_MIN_SWEEP && sweep <= ARC_MAX_SWEEP;
    }

    private static Result arc(List<Vec2> pts, int n, Circle c) {
        double sweep = StrokeFit.sweep(pts, c.centre());
        double a0 = StrokeFit.angle(pts.get(0), c.centre());
        int steps = Math.max(2, (int) Math.ceil(Math.abs(sweep) / Math.toRadians(ARC_STEP_DEGREES)));
        List<Vec2> poly = new ArrayList<>(steps + 1);
        for (int i = 0; i <= steps; i++) poly.add(onCircle(c.centre(), c.radius(), a0 + sweep * i / steps));
        return open(Shape.ARC, poly, n);
    }

    /** Two straight legs with a corner: a wedge, a column, or null when the corner is neither. */
    private static Result legs(List<Vec2> pts, double len, int n, Corner corner) {
        double turn = Math.acos(Math.max(-1, Math.min(1, corner.first().dir().dot(corner.second().dir()))));
        double inside = Math.PI - turn;
        if (inside <= COLUMN_ANGLE) return column(pts, n, corner);
        if (inside > WEDGE_ANGLE) return null;
        Vec2 apex = StrokeFit.cross(corner.first(), corner.second());
        Vec2 knee = pts.get(corner.index());
        if (apex == null || apex.distance(knee) > 0.3 * len) apex = knee;
        return open(Shape.WEDGE, List.of(corner.first().project(pts.get(0)), apex,
                corner.second().project(pts.get(pts.size() - 1))), n);
    }

    /** A stroke that goes out and comes back alongside: two files, side by side, the drawn rows apart. */
    private static Result column(List<Vec2> pts, int n, Corner corner) {
        Line out = corner.first(), back = corner.second();
        double outLen = pts.get(0).distance(pts.get(corner.index())), backLen = pts.get(corner.index()).distance(pts.get(pts.size() - 1));
        if (Math.min(outLen, backLen) < COLUMN_LEGS * Math.max(outLen, backLen)) return null;
        Vec2 d = out.dir().minus(back.dir());
        d = d.scale(1 / d.length());
        Vec2 side = new Vec2(d.y(), -d.x());
        Vec2 mid = pts.get(0).lerp(pts.get(pts.size() - 1), 0.5);
        double l1 = out.centre().minus(mid).dot(side), l2 = back.centre().minus(mid).dot(side);
        double width = Math.max(Math.abs(l1 - l2), SPACING);
        double centre = (l1 + l2) / 2;
        double sign = l1 >= l2 ? 1 : -1;
        int rows = Math.max(1, (n + 1) / 2);
        double legLen = (outLen + backLen) / 2;
        double gap = rows < 2 ? 0 : Math.max(SPACING, legLen / (rows - 1));
        List<Slot> slots = new ArrayList<>(n);
        for (int i = 0; i < n; i++) slots.add(new Slot(filePoint(mid, d, side, i / 2 * gap, centre + sign * (i % 2 == 0 ? width : -width) / 2), d));
        double span = rows < 2 ? legLen : (rows - 1) * gap;
        List<Vec2> outline = List.of(filePoint(mid, d, side, 0, centre + sign * width / 2), filePoint(mid, d, side, span, centre + sign * width / 2),
                filePoint(mid, d, side, span, centre - sign * width / 2), filePoint(mid, d, side, 0, centre - sign * width / 2));
        return new Result(Shape.COLUMN, outline, slots);
    }

    // --- placing slots ---

    /** An open shape: its slots evenly along the polyline, grown about its middle first if they would crowd. */
    private static Result open(Shape shape, List<Vec2> poly, int n) {
        poly = grown(poly, n);
        double len = StrokeFit.length(poly);
        List<Slot> slots = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            double s = n == 1 ? len / 2 : len * i / (n - 1);
            Vec2 t = tangent(poly, s, len);
            slots.add(new Slot(StrokeFit.pointAt(poly, s), new Vec2(t.y(), -t.x())));
        }
        return new Result(shape, poly, slots);
    }

    private static List<Vec2> grown(List<Vec2> poly, int n) {
        double have = StrokeFit.length(poly), need = (n - 1) * SPACING;
        if (n < 2 || have >= need) return poly;
        Vec2 pivot = StrokeFit.pointAt(poly, have / 2);
        double k = need / have;
        List<Vec2> out = new ArrayList<>(poly.size());
        for (Vec2 p : poly) out.add(pivot.plus(p.minus(pivot).scale(k)));
        return out;
    }

    /** The way the polyline runs at {@code s}, over half a block either side so a corner is split evenly. */
    private static Vec2 tangent(List<Vec2> poly, double s, double len) {
        double h = Math.min(0.5, len / 2);
        Vec2 d = StrokeFit.pointAt(poly, Math.min(len, s + h)).minus(StrokeFit.pointAt(poly, Math.max(0, s - h)));
        double l = d.length();
        return l < 1e-9 ? new Vec2(1, 0) : d.scale(1 / l);
    }

    private static Vec2 onCircle(Vec2 centre, double r, double angle) {
        return new Vec2(centre.x() + r * Math.cos(angle), centre.y() + r * Math.sin(angle));
    }

    private static Vec2 filePoint(Vec2 origin, Vec2 along, Vec2 side, double a, double lateral) {
        return origin.plus(along.scale(a)).plus(side.scale(lateral));
    }
}
