package com.cybersicilian.exile_wilderness.world.places;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntBinaryOperator;

/**
 * A memo for a pure function of the block column, holding any int but {@link Integer#MIN_VALUE} (QuartCache's sibling
 * for values per block rather than per quart). Columns are kept in square tiles; when too many tiles are held, all are
 * dropped and read again as asked. Safe from any number of threads at once: two threads may both work out the same
 * column, never get a wrong one, since the function is pure and an int is written whole.
 */
final class ColumnCache {
    /** Columns along a tile's side (a power of two). */
    private static final int SIDE_BITS = 5;
    private static final int SIDE = 1 << SIDE_BITS;
    private static final int MASK = SIDE - 1;
    private static final int UNKNOWN = Integer.MIN_VALUE;

    private final Map<Long, int[]> tiles = new ConcurrentHashMap<>();
    private final int most;
    private final IntBinaryOperator read;

    /**
     * @param most tiles held at most ({@code most} × 4 KiB)
     * @param read the value at column (x, z), never {@link Integer#MIN_VALUE}
     */
    ColumnCache(int most, IntBinaryOperator read) {
        this.most = most;
        this.read = read;
    }

    int at(int x, int z) {
        long key = ((long) (x >> SIDE_BITS) << 32) ^ ((z >> SIDE_BITS) & 0xFFFFFFFFL);
        int[] tile = tiles.get(key);
        if (tile == null) {
            if (tiles.size() >= most) {
                tiles.clear();
            }
            tile = tiles.computeIfAbsent(key, k -> {
                int[] t = new int[SIDE * SIDE];
                Arrays.fill(t, UNKNOWN);
                return t;
            });
        }
        int i = (x & MASK) << SIDE_BITS | (z & MASK);
        int held = tile[i];
        if (held != UNKNOWN) {
            return held;
        }
        int v = read.applyAsInt(x, z);
        tile[i] = v;
        return v;
    }
}
