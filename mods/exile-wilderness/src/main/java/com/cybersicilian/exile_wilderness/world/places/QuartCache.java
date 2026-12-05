package com.cybersicilian.exile_wilderness.world.places;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntBinaryOperator;

/**
 * A memo for a pure function of the quart (a 4×4 column of blocks, the biome grid), holding small non-negative values
 * (0 to 254). The quarts are kept in square tiles; when too many tiles are held, all are dropped and read again as
 * asked. Safe from any number of threads at once: two threads may both work out the same quart, never get a wrong one,
 * since the function is pure.
 */
final class QuartCache {
    /** Quarts along a tile's side (a power of two). */
    private static final int SIDE_BITS = 6;
    private static final int SIDE = 1 << SIDE_BITS;
    private static final int MASK = SIDE - 1;

    private final Map<Long, byte[]> tiles = new ConcurrentHashMap<>();
    private final int most;
    private final IntBinaryOperator read;

    /**
     * @param most tiles held at most ({@code most} × 4 KiB)
     * @param read the value at quart (qx, qz), 0 to 254
     */
    QuartCache(int most, IntBinaryOperator read) {
        this.most = most;
        this.read = read;
    }

    int at(int qx, int qz) {
        long key = ((long) (qx >> SIDE_BITS) << 32) ^ ((qz >> SIDE_BITS) & 0xFFFFFFFFL);
        byte[] tile = tiles.get(key);
        if (tile == null) {
            if (tiles.size() >= most) {
                tiles.clear();
            }
            tile = tiles.computeIfAbsent(key, k -> new byte[SIDE * SIDE]);
        }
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
