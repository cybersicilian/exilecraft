package com.cybersicilian.exile_wilderness.world.places;

import java.util.function.IntBinaryOperator;

/**
 * A memo for a pure function of the quart (a 4×4 column of blocks, the biome grid), holding small non-negative values
 * (0 to 254). The quarts are kept in square tiles, bounded by TileGenerations, which drops the tiles least lately used
 * rather than all at once. Safe from any number of threads at once: two threads may both work out the same quart, never
 * get a wrong one, since the function is pure.
 */
final class QuartCache {
    /** Quarts along a tile's side (a power of two). */
    private static final int SIDE_BITS = 6;
    private static final int SIDE = 1 << SIDE_BITS;
    private static final int MASK = SIDE - 1;

    private final TileGenerations<byte[]> tiles;
    private final IntBinaryOperator read;

    /**
     * @param most tiles held at most ({@code most} × 4 KiB)
     * @param read the value at quart (qx, qz), 0 to 254
     */
    QuartCache(int most, IntBinaryOperator read) {
        this.tiles = new TileGenerations<>(most, () -> new byte[SIDE * SIDE]);
        this.read = read;
    }

    int at(int qx, int qz) {
        byte[] tile = tiles.get(((long) (qx >> SIDE_BITS) << 32) ^ ((qz >> SIDE_BITS) & 0xFFFFFFFFL));
        int i = (qx & MASK) << SIDE_BITS | (qz & MASK);
        int held = tile[i] & 0xFF;
        if (held != 0) {
            return held - 1;
        }
        int v = read.applyAsInt(qx, qz);
        tile[i] = (byte) (v + 1);
        return v;
    }
}
