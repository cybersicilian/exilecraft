package com.cybersicilian.exile_wilderness.world.noise;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.CubicSpline;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseChunk;

/**
 * Limits on a density function over a whole run of heights, without reading its noise (docs/performance.md § Sky
 * culling). Interval arithmetic over a chunk's own functions: what depends on the column alone is read once, exactly;
 * a gradient's two ends give its range; a 3D noise counts for the most it can ever be; anything unknown has no limit.
 * So a limit may be loose but is never wrong, and a caller may skip what it rules out.
 *
 * <p>One instance per noise chunk and thread. {@code inside} says the columns asked about lie in the chunk's flat
 * caches, which answer every height alike; outside them a flat cache reads what it wraps at the height asked.
 */
final class DensityBounds {
    /** Room for rounding: what is compared against a limit keeps this far from it. */
    static final double SLACK = 1e-4;

    private final boolean inside;
    private final Map<DensityFunction, Node> nodes = new IdentityHashMap<>();
    private int x;
    private int z;
    private int y0;
    private int y1;
    private long column;
    private long ask;
    private int built = Integer.MAX_VALUE;

    DensityBounds(boolean inside) {
        this.inside = inside;
    }

    /** A function's limits at one column ({@link #at}). */
    Node column(DensityFunction f) {
        return node(f, null);
    }

    /** A function's limits over every block of a chunk, whose noise cells have their corners at these columns. */
    Node blocks(DensityFunction f, int[] xs, int[] zs) {
        return new Blocks(xs, zs).node(f);
    }

    void at(int x, int z) {
        if (column == 0 || x != this.x || z != this.z) {
            this.x = x;
            this.z = z;
            column++;
            ask++;
        }
    }

    /** The heights asked about, both ends included. */
    void heights(int y0, int y1) {
        this.y0 = y0;
        this.y1 = y1;
        ask++;
    }

    /** Structures shape the land no higher than this ({@code Beardifier}); unknown until said. */
    void built(int top) {
        built = top;
    }

    /** The most the function can be at the column and heights set. */
    double upper(Node n) {
        n.read();
        return n.hi;
    }

    abstract class Node {
        double lo;
        double hi;
        /** The same at every height of a column. */
        boolean flat;
        private long read;

        final void read() {
            if (read != ask) {
                read = ask;
                eval();
            }
        }

        abstract void eval();

        final void set(double lo, double hi) {
            // A sum or product of unlimited ranges may be no number at all: no limit then
            this.lo = lo == lo ? lo : Double.NEGATIVE_INFINITY;
            this.hi = hi == hi ? hi : Double.POSITIVE_INFINITY;
        }
    }

    private final class Fixed extends Node {
        Fixed(double lo, double hi) {
            set(lo, hi);
            flat = lo == hi;
        }

        @Override
        void eval() {
        }
    }

    /** A function of the column alone: its own value there. */
    private final class Point extends Node {
        private final DensityFunction f;
        private long at;

        Point(DensityFunction f) {
            this.f = f;
            flat = true;
        }

        @Override
        void eval() {
            if (at != column) {
                at = column;
                double v = f.compute(new DensityFunction.SinglePointContext(x, 0, z));
                set(v, v);
            }
        }
    }

    private Node unlimited() {
        return new Fixed(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    private Node own(DensityFunction f) {
        return new Fixed(f.minValue(), f.maxValue());
    }

    /** @param blocks the chunk's blocks when f is read block by block, or null at a column */
    private Node node(DensityFunction f, Blocks blocks) {
        Map<DensityFunction, Node> known = blocks == null ? nodes : blocks.nodes;
        Node n = known.get(f);
        if (n == null) {
            n = make(f, blocks);
            // Between cell corners a column's value isn't known, so only its own limits hold
            if (n.flat && !(n instanceof Fixed)) {
                n = blocks == null ? new Point(f) : own(f);
            }
            known.put(f, n);
        }
        return n;
    }

    private Node make(DensityFunction f, Blocks blocks) {
        if (blocks != null && f instanceof NoiseChunk.NoiseInterpolator i) {
            return blocks.new Corners(column(i.wrapped()));
        }
        return switch (f) {
            case DensityFunctions.BeardifierOrMarker b -> b.minValue() == b.maxValue() ? own(b) : new Shaped();
            case DensityFunctions.HolderHolder h -> node(h.function().value(), blocks);
            case NoiseChunk.FlatCache c when inside && blocks == null -> new Point(c);
            case DensityFunctions.MarkerOrMarked m -> switch (m.type()) {
                case FlatCache, CacheOnce, CacheAllInCell -> node(m.wrapped(), blocks);
                // Answers with whichever height of the column was read first
                case Cache2D -> {
                    Node n = node(m.wrapped(), null);
                    yield n.flat ? blocks == null ? n : own(m.wrapped()) : unlimited();
                }
                case Interpolated -> unlimited();
            };
            // With no old chunks to blend into (SkyCull asks for that) it hands its input on
            case DensityFunctions.BlendDensity b -> node(b.input(), blocks);
            case DensityFunctions.TwoArgumentSimpleFunction t -> switch (t.type()) {
                case ADD -> new Sum(node(t.argument1(), blocks), node(t.argument2(), blocks));
                case MUL -> new Product(node(t.argument1(), blocks), node(t.argument2(), blocks));
                case MIN -> new Least(t.argument1(), t.argument2(), blocks);
                case MAX -> new Most(node(t.argument1(), blocks), node(t.argument2(), blocks));
            };
            case DensityFunctions.Mapped m -> new Curve(m, node(m.input(), blocks));
            case DensityFunctions.Clamp c -> new Clamped(c, node(c.input(), blocks));
            case DensityFunctions.RangeChoice r -> new Choice(r, blocks);
            case DensityFunctions.YClampedGradient g -> new Gradient(g);
            case DensityFunctions.Spline s -> new Splined(s.spline(), blocks);
            case DensityFunctions.Noise n when n.yScale() == 0 -> flat(f, List.of());
            case DensityFunctions.ShiftedNoise s when s.yScale() == 0 ->
                    flat(f, List.of(s.shiftX(), s.shiftY(), s.shiftZ()));
            case DensityFunctions.ShiftA a -> flat(f, List.of());
            case DensityFunctions.ShiftB b -> flat(f, List.of());
            case Bounded b when b.heightFree() -> flat(f, b.reads());
            case Bounded b when b.reads().size() == 1 -> new Wrapped(b, node(b.reads().getFirst(), blocks));
            default -> known(f) ? own(f) : unlimited();
        };
    }

    /** Vanilla's and our own limits are right; another mod's are trusted only for a constant. */
    private static boolean known(DensityFunction f) {
        String name = f.getClass().getName();
        return name.startsWith("net.minecraft.") || name.startsWith("com.cybersicilian.") || f.minValue() == f.maxValue();
    }

    private Node flat(DensityFunction f, List<DensityFunction> reads) {
        for (DensityFunction r : reads) {
            if (!column(r).flat) {
                return own(f);
            }
        }
        return new Point(f);
    }

    private static double times(double a, double b) {
        return a == 0 || b == 0 ? 0 : a * b;
    }

    private final class Sum extends Node {
        private final Node a;
        private final Node b;

        Sum(Node a, Node b) {
            this.a = a;
            this.b = b;
            flat = a.flat && b.flat;
        }

        @Override
        void eval() {
            a.read();
            b.read();
            set(a.lo + b.lo, a.hi + b.hi);
        }
    }

    private final class Product extends Node {
        private final Node a;
        private final Node b;

        Product(Node a, Node b) {
            this.a = a;
            this.b = b;
            flat = a.flat && b.flat;
        }

        @Override
        void eval() {
            a.read();
            b.read();
            double p = times(a.lo, b.lo);
            double q = times(a.lo, b.hi);
            double r = times(a.hi, b.lo);
            double s = times(a.hi, b.hi);
            set(Math.min(Math.min(p, q), Math.min(r, s)), Math.max(Math.max(p, q), Math.max(r, s)));
        }
    }

    /** The lesser of two. Where the first is already under zero the second (the caves, as a rule) isn't looked at. */
    private final class Least extends Node {
        private final Node a;
        private final DensityFunction second;
        private final Blocks blocks;
        private Node b;

        Least(DensityFunction first, DensityFunction second, Blocks blocks) {
            this.a = node(first, blocks);
            this.second = second;
            this.blocks = blocks;
            flat = a.flat && second().flat;
        }

        private Node second() {
            if (b == null) {
                b = node(second, blocks);
            }
            return b;
        }

        @Override
        void eval() {
            a.read();
            if (a.hi <= 0) {
                set(Double.NEGATIVE_INFINITY, a.hi);
                return;
            }
            Node n = second();
            n.read();
            set(Math.min(a.lo, n.lo), Math.min(a.hi, n.hi));
        }
    }

    private final class Most extends Node {
        private final Node a;
        private final Node b;

        Most(Node a, Node b) {
            this.a = a;
            this.b = b;
            flat = a.flat && b.flat;
        }

        @Override
        void eval() {
            a.read();
            b.read();
            set(Math.max(a.lo, b.lo), Math.max(a.hi, b.hi));
        }
    }

    private final class Curve extends Node {
        private final DensityFunctions.Mapped f;
        private final Node in;

        Curve(DensityFunctions.Mapped f, Node in) {
            this.f = f;
            this.in = in;
            flat = in.flat;
        }

        @Override
        void eval() {
            in.read();
            switch (f.type()) {
                case ABS, SQUARE -> {
                    double a = Math.abs(in.lo);
                    double b = Math.abs(in.hi);
                    double least = in.lo <= 0 && in.hi >= 0 ? 0 : Math.min(a, b);
                    double most = Math.max(a, b);
                    boolean square = f.type() == DensityFunctions.Mapped.Type.SQUARE;
                    set(square ? least * least : least, square ? most * most : most);
                }
                case CUBE -> set(in.lo * in.lo * in.lo, in.hi * in.hi * in.hi);
                case HALF_NEGATIVE -> set(in.lo > 0 ? in.lo : in.lo * 0.5, in.hi > 0 ? in.hi : in.hi * 0.5);
                case QUARTER_NEGATIVE -> set(in.lo > 0 ? in.lo : in.lo * 0.25, in.hi > 0 ? in.hi : in.hi * 0.25);
                case SQUEEZE -> set(squeeze(in.lo), squeeze(in.hi));
            }
        }

        private static double squeeze(double v) {
            double c = Math.clamp(v, -1.0, 1.0);
            return c / 2 - c * c * c / 24;
        }
    }

    private final class Clamped extends Node {
        private final DensityFunctions.Clamp f;
        private final Node in;

        Clamped(DensityFunctions.Clamp f, Node in) {
            this.f = f;
            this.in = in;
            flat = in.flat;
        }

        @Override
        void eval() {
            in.read();
            set(Math.clamp(in.lo, f.minValue(), f.maxValue()), Math.clamp(in.hi, f.minValue(), f.maxValue()));
        }
    }

    private final class Choice extends Node {
        private final DensityFunctions.RangeChoice f;
        private final Node in;
        private final Node yes;
        private final Node no;

        Choice(DensityFunctions.RangeChoice f, Blocks blocks) {
            this.f = f;
            this.in = node(f.input(), blocks);
            this.yes = node(f.whenInRange(), blocks);
            this.no = node(f.whenOutOfRange(), blocks);
            flat = in.flat && yes.flat && no.flat;
        }

        @Override
        void eval() {
            in.read();
            boolean always = in.lo >= f.minInclusive() && in.hi < f.maxExclusive();
            boolean never = in.hi < f.minInclusive() || in.lo >= f.maxExclusive();
            if (!never) {
                yes.read();
            }
            if (!always) {
                no.read();
            }
            if (always || never) {
                Node n = always ? yes : no;
                set(n.lo, n.hi);
            } else {
                set(Math.min(yes.lo, no.lo), Math.max(yes.hi, no.hi));
            }
        }
    }

    private final class Gradient extends Node {
        private final DensityFunctions.YClampedGradient f;

        Gradient(DensityFunctions.YClampedGradient f) {
            this.f = f;
        }

        @Override
        void eval() {
            double a = f.compute(new DensityFunction.SinglePointContext(0, y0, 0));
            double b = f.compute(new DensityFunction.SinglePointContext(0, y1, 0));
            set(Math.min(a, b), Math.max(a, b));
        }
    }

    /** What structures add to the land: nothing over the highest of them. */
    private final class Shaped extends Node {
        @Override
        void eval() {
            if (y0 > built) {
                set(0, 0);
            } else {
                set(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
            }
        }
    }

    /** One of our own functions over another: it says what it does to the other's limits ({@link Bounded}). */
    private final class Wrapped extends Node {
        private final Bounded f;
        private final Node in;

        Wrapped(Bounded f, Node in) {
            this.f = f;
            this.in = in;
        }

        @Override
        void eval() {
            in.read();
            set(f.lower(in.lo, y0, y1), f.upper(in.hi, y0, y1));
        }
    }

    /** A spline whose coordinate, or a value of it, changes with height. */
    private final class Splined extends Node {
        private final CubicSpline<DensityFunctions.Spline.Point, DensityFunctions.Spline.Coordinate> spline;
        private final Node in;
        private final float[] at;
        private final float[] slope;
        private final List<Splined> values = new ArrayList<>();

        Splined(CubicSpline<DensityFunctions.Spline.Point, DensityFunctions.Spline.Coordinate> spline, Blocks blocks) {
            this.spline = spline;
            if (spline instanceof CubicSpline.Multipoint<DensityFunctions.Spline.Point, DensityFunctions.Spline.Coordinate> m) {
                in = node(m.coordinate().function().value(), blocks);
                at = m.locations();
                slope = m.derivatives();
                flat = in.flat;
                for (var v : m.values()) {
                    Splined s = new Splined(v, blocks);
                    values.add(s);
                    flat &= s.flat;
                }
            } else {
                in = null;
                at = slope = null;
                flat = true;
            }
        }

        @Override
        void eval() {
            if (in == null) {
                set(spline.minValue(), spline.maxValue());
                return;
            }
            in.read();
            int last = at.length - 1;
            int from = last;
            while (from > 0 && in.lo < at[from]) {
                from--;
            }
            int to = 0;
            while (to < last && in.hi > at[to]) {
                to++;
            }
            double least = Double.POSITIVE_INFINITY;
            double most = Double.NEGATIVE_INFINITY;
            // Between level points the curve keeps between their values; a sloped one may pass them
            for (int i = from; i <= Math.max(from, to); i++) {
                if (slope[i] != 0) {
                    set(spline.minValue(), spline.maxValue());
                    return;
                }
                Splined v = values.get(i);
                v.read();
                least = Math.min(least, v.lo);
                most = Math.max(most, v.hi);
            }
            set(least, most);
        }
    }

    /** A chunk's blocks: an interpolated function keeps between its values at the corners of the cells. */
    private final class Blocks {
        private final Map<DensityFunction, Node> nodes = new IdentityHashMap<>();
        private final int[] xs;
        private final int[] zs;

        Blocks(int[] xs, int[] zs) {
            this.xs = xs;
            this.zs = zs;
        }

        Node node(DensityFunction f) {
            return DensityBounds.this.node(f, this);
        }

        private final class Corners extends Node {
            private final Node corner;

            Corners(Node corner) {
                this.corner = corner;
            }

            @Override
            void eval() {
                double least = Double.POSITIVE_INFINITY;
                double most = Double.NEGATIVE_INFINITY;
                for (int cx : xs) {
                    for (int cz : zs) {
                        at(cx, cz);
                        corner.read();
                        least = Math.min(least, corner.lo);
                        most = Math.max(most, corner.hi);
                    }
                }
                set(least, most);
            }
        }
    }
}
