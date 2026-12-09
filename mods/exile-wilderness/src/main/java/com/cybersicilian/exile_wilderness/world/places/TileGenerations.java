package com.cybersicilian.exile_wilderness.world.places;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The tiles of a bounded memo (ColumnCache, QuartCache), kept in two generations: a new tile goes into the young one, and
 * a tile asked for from the old one moves up into the young. When the young generation is full it becomes the old one
 * and the old one is dropped, so at most {@code most} tiles are held and those still in use live on. (The memos used to
 * drop every tile when full, so a survey of the whole globe, which outgrows them, read again the very columns it was
 * working on: #2479.)
 *
 * <p>Safe from any number of threads at once. A race can only cost work: two threads may make the same tile, or a
 * turnover may drop a tile another thread is still filling; the memo's function is pure, so no answer is ever wrong.
 *
 * @param <T> a tile
 */
final class TileGenerations<T> {
    /** Tiles per generation: half the most held. */
    private final int half;
    private final Supplier<T> fresh;
    private volatile Map<Long, T> young = new ConcurrentHashMap<>();
    private volatile Map<Long, T> old = new ConcurrentHashMap<>();

    /**
     * @param most tiles held at most
     * @param fresh a new, empty tile
     */
    TileGenerations(int most, Supplier<T> fresh) {
        this.half = Math.max(1, most / 2);
        this.fresh = fresh;
    }

    /** The tile under the key: the young generation's, else the old one's moved up, else a new one. */
    T get(long key) {
        Map<Long, T> y = young;
        T tile = y.get(key);
        if (tile != null) {
            return tile;
        }
        if (y.size() >= half) {
            y = turnOver(y);
        }
        T kept = old.get(key);
        if (kept != null) {
            T had = y.putIfAbsent(key, kept);
            return had == null ? kept : had;
        }
        return y.computeIfAbsent(key, k -> fresh.get());
    }

    /** The young generation becomes the old one (the old is dropped), unless another thread already turned it over. */
    private synchronized Map<Long, T> turnOver(Map<Long, T> full) {
        if (young == full) {
            old = full;
            young = new ConcurrentHashMap<>();
        }
        return young;
    }
}
