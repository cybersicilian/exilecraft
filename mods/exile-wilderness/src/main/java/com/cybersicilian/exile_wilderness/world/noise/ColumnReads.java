package com.cybersicilian.exile_wilderness.world.noise;

import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * A router's density functions for reading single points down a column, as a probe does that works heights out from
 * the seed (the drainage plan, a terrain height), with the repeats chunk fill never pays: what's marked
 * {@code flat_cache} or {@code cache_2d} (the continents, erosion, ridges, the warp and the splines built on them, all
 * read on the ball here) is worked out once per column instead of at every height tried, and a function the graph
 * reaches twice (a shared holder, {@code cache_once}) once per point. The values are the plain function's, exactly:
 * a 2D-marked function doesn't read y, and the rest is pure in the point.
 *
 * <p>The caches keep the last column and point, so each thread needs its own copy ({@link #of} makes one).
 */
public final class ColumnReads {
    private static final KeyDispatchDataCodec<?> FLAT = DensityFunctions.flatCache(DensityFunctions.zero()).codec();
    private static final KeyDispatchDataCodec<?> TWO_D = DensityFunctions.cache2d(DensityFunctions.zero()).codec();
    private static final KeyDispatchDataCodec<?> ONCE = DensityFunctions.cacheOnce(DensityFunctions.zero()).codec();

    private ColumnReads() {
    }

    /** A copy of {@code f} with its own column and point caches, for one thread. */
    public static DensityFunction of(DensityFunction f) {
        return f.mapAll(new Caching());
    }

    /**
     * Copies for one thread that share their caches: the functions several of them read (the continents under both the
     * smooth and the final density) are worked out once per column between them.
     */
    public static UnaryOperator<DensityFunction> shared() {
        Caching caching = new Caching();
        return f -> f.mapAll(caching);
    }

    /** Rewires bottom-up; one cache per distinct function, so a function reached twice shares its cache. */
    private static final class Caching implements DensityFunction.Visitor {
        private final Map<DensityFunction, DensityFunction> made = new HashMap<>();

        @Override
        public DensityFunction apply(DensityFunction f) {
            return made.computeIfAbsent(f, Caching::wrap);
        }

        private static DensityFunction wrap(DensityFunction f) {
            if (f instanceof DensityFunctions.MarkerOrMarked m) {
                KeyDispatchDataCodec<?> codec = m.codec();
                if (codec == FLAT || codec == TWO_D) {
                    return new Column(m.wrapped());
                }
                if (codec == ONCE) {
                    return new Point(m.wrapped());
                }
            }
            return f instanceof DensityFunctions.HolderHolder ? new Point(f) : f;
        }
    }

    /** Remembers the value at the last column. */
    private static final class Column extends Cached {
        private int x = Integer.MIN_VALUE;
        private int z = Integer.MIN_VALUE;
        private double value;

        Column(DensityFunction wrapped) {
            super(wrapped);
        }

        @Override
        public double compute(FunctionContext ctx) {
            int bx = ctx.blockX();
            int bz = ctx.blockZ();
            if (bx != x || bz != z) {
                value = wrapped.compute(ctx);
                x = bx;
                z = bz;
            }
            return value;
        }
    }

    /** Remembers the value at the last point. */
    private static final class Point extends Cached {
        private int x = Integer.MIN_VALUE;
        private int y;
        private int z;
        private double value;

        Point(DensityFunction wrapped) {
            super(wrapped);
        }

        @Override
        public double compute(FunctionContext ctx) {
            int bx = ctx.blockX();
            int by = ctx.blockY();
            int bz = ctx.blockZ();
            if (bx != x || by != y || bz != z) {
                value = wrapped.compute(ctx);
                x = bx;
                y = by;
                z = bz;
            }
            return value;
        }
    }

    /** A cache in front of a function: plain fills, its own bounds, and it stays itself when mapped again. */
    private abstract static class Cached implements DensityFunction {
        final DensityFunction wrapped;

        Cached(DensityFunction wrapped) {
            this.wrapped = wrapped;
        }

        @Override
        public void fillArray(double[] values, ContextProvider provider) {
            provider.fillAllDirectly(values, this);
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(this);
        }

        @Override
        public double minValue() {
            return wrapped.minValue();
        }

        @Override
        public double maxValue() {
            return wrapped.maxValue();
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return wrapped.codec();
        }
    }
}
