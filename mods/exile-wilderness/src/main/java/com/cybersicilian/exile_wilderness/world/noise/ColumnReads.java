package com.cybersicilian.exile_wilderness.world.noise;

import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * A router's density functions for reading single points down a column, as a probe does that works heights out from
 * the seed (the drainage plan, a terrain height), with the repeats chunk fill never pays, and the markers read as chunk
 * fill reads them: what's marked {@code flat_cache} is worked out once per 4x4 column at y = 0 (NoiseChunk.FlatCache),
 * so a function under it that does read y (Tectonic's mountain ridges) gives the terrain's value, not one for whatever
 * height was tried; {@code cache_2d} once per column; and a function the graph reaches twice (a shared holder,
 * {@code cache_once}) once per point. Every other value is the plain function's.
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
                if (codec == FLAT) {
                    return new Flat(m.wrapped());
                }
                if (codec == TWO_D) {
                    return new Column(m.wrapped());
                }
                if (codec == ONCE) {
                    return new Point(m.wrapped());
                }
            }
            return f instanceof DensityFunctions.HolderHolder ? new Point(f) : f;
        }
    }

    /** The value at y = 0 of the last 4x4 column, as NoiseChunk.FlatCache fills it. */
    private static final class Flat extends Cached {
        private int x = Integer.MIN_VALUE;
        private int z = Integer.MIN_VALUE;
        private double value;

        Flat(DensityFunction wrapped) {
            super(wrapped);
        }

        @Override
        public double compute(FunctionContext ctx) {
            int qx = ctx.blockX() & ~3;
            int qz = ctx.blockZ() & ~3;
            if (qx != x || qz != z) {
                value = wrapped.compute(new SinglePointContext(qx, 0, qz));
                x = qx;
                z = qz;
            }
            return value;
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
