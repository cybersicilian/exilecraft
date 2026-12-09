package com.cybersicilian.exile_wilderness.world.places;

import java.util.Arrays;
import java.util.function.IntBinaryOperator;

/**
 * A memo for a pure function of the block column, holding any int but {@link Integer#MIN_VALUE} (QuartCache's sibling
 * for values per block rather than per quart). Columns are kept in square tiles, bounded by TileGenerations, which
 * drops the tiles least lately used rather than all at once. Safe from any number of threads at once: two threads may
 * both work out the same column, never get a wrong one, since the function is pure and an int is written whole.
 */
final class ColumnCache {
    /** Columns along a tile's side (a power of two). */
    private static final int SIDE_BITS = 5;
    private static final int SIDE = 1 << SIDE_BITS;
    private static final int MASK = SIDE - 1;
    private static final int UNKNOWN = Integer.MIN_VALUE;

    private final TileGenerations<int[]> tiles;
    private final IntBinaryOperator read;

    /**
     * @param most tiles held at most ({@code most} × 4 KiB)
     * @param read the value at column (x, z), never {@link Integer#MIN_VALUE}
     */
    ColumnCache(int most, IntBinaryOperator read) {
        this.tiles = new TileGenerations<>(most, () -> {
            int[] t = new int[SIDE * SIDE];
            Arrays.fill(t, UNKNOWN);
            return t;
        });
        this.read = read;
    }

    int at(int x, int z) {
        int[] tile = tiles.get(((long) (x >> SIDE_BITS) << 32) ^ ((z >> SIDE_BITS) & 0xFFFFFFFFL));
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
