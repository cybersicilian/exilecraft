package com.cybersicilian.exile_wilderness.world.globe;

import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Each thread's memo of flat globe reads: a noise read on the ball whose value depends on the map column alone
 * ({@link SphereNoise} with no vertical scale and a flat warp, {@link SphereShift} not lifted). Chunk generation
 * reads such a field at many heights of one column: the aquifer's surface probe steps down a column eight blocks at
 * a time past the chunk's flat cache, and the climate sampler reads temperature and humidity at every biome height.
 * Each of those re-ran the whole noise on the ball; with the memo a column's flat read runs once per thread.
 *
 * <p>Exact: a function keeps one id for its life ({@link #id()}, never reused), and an entry answers only its own
 * id and column, so a hit returns what the read would have. A copy made by mapAll (a chunk's caches round its warp)
 * gets an id of its own, because its warp may answer a column differently (a flat cache snaps to quart corners).
 * Entries hold no references, so the memo keeps no chunk alive. Direct-mapped: a collision just recomputes.
 */
final class FlatMemo {
    private static final int BITS = 11;
    private static final int SIZE = 1 << BITS;
    private static final int SHIFT = 32 - BITS;
    private static final AtomicLong IDS = new AtomicLong(1);
    private static final ThreadLocal<FlatMemo> LOCAL = ThreadLocal.withInitial(FlatMemo::new);

    /** Vanilla wrappers that pass a column's value through without reading the height (matched by simple name). */
    private static final Set<String> FLAT_WRAPPERS = Set.of("Marker", "HolderHolder", "Ap2", "MulOrAdd", "Mapped",
            "Clamp", "Constant");

    private final long[] ids = new long[SIZE];
    private final int[] xs = new int[SIZE];
    private final int[] zs = new int[SIZE];
    private final double[] values = new double[SIZE];

    private FlatMemo() {
    }

    /** A new function's id: never 0 (an empty entry), never given twice. */
    static long id() {
        return IDS.getAndIncrement();
    }

    static FlatMemo local() {
        return LOCAL.get();
    }

    /**
     * The entry for a function's read of a column: the column hashed, plus the id by Fibonacci hashing, top bits
     * kept, so a chunk's functions (consecutive ids) never share an entry for one column (64 in a row stay apart).
     */
    int index(long id, int x, int z) {
        return ((x * 0x9E3779B1 ^ z * 0x85EBCA6B) + (int) id * 0x9E3779B9) >>> SHIFT;
    }

    boolean has(int i, long id, int x, int z) {
        return ids[i] == id && xs[i] == x && zs[i] == z;
    }

    double value(int i) {
        return values[i];
    }

    double put(int i, long id, int x, int z, double value) {
        ids[i] = id;
        xs[i] = x;
        zs[i] = z;
        values[i] = value;
        return value;
    }

    /**
     * True when a warp reads the map column alone: built only from flat globe reads, constants and vanilla's
     * pass-through wrappers (caches, holders, arithmetic). Anything else (a lifted shift, a 3D noise, a gradient,
     * another mod's type) counts as reading the height, so its noise is never memoised.
     */
    static boolean flat(DensityFunction f) {
        boolean[] flat = {true};
        f.mapAll(g -> {
            flat[0] &= switch (g) {
                case SphereShift s -> s.flat();
                case SphereNoise n -> n.flat();
                default -> g.minValue() == g.maxValue()
                        || g.getClass().getName().startsWith("net.minecraft.")
                        && FLAT_WRAPPERS.contains(g.getClass().getSimpleName());
            };
            return g;
        });
        return flat[0];
    }
}
