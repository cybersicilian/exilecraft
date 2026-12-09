package com.cybersicilian.exile_core.world.gen;

import com.google.common.collect.MapMaker;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Remembered answers of the noise generator's {@code getBaseHeight} (docs/performance.md § Chunk generation). Each call
 * builds a one-column noise chunk, wraps the whole router for it and scans the column from the top; structure starts
 * ask it again and again for the same columns (a jigsaw piece's target for every candidate and turn, a start's four
 * corners, landmark floors). The answer is a pure function of the column, the heightmap, the level's height range and
 * the world's noise, so a kept answer is the one the scan would give.
 *
 * <p>One table per RandomState (weakly held), dropped when its router is replaced (the globe moves a layer's router
 * onto its ball after the state is made). Direct-mapped and shared by the worker threads without locks: an entry is
 * immutable and published whole, so a reader sees a whole entry or an older one, and a miss just scans. Off with
 * {@code -Dexile.baseHeightCache=false}, the switch to try first if a structure ever stands at a height its terrain
 * didn't give it.
 */
public final class BaseHeights {
    public static final boolean ON = !"false".equals(System.getProperty("exile.baseHeightCache"));

    private static final int BITS = 13;
    private static final int SHIFT = 32 - BITS;
    private static final ConcurrentMap<RandomState, BaseHeights> BY_STATE = new MapMaker().weakKeys().makeMap();

    private record Entry(int x, int z, long key, int height) {
    }

    private final NoiseRouter router;
    private final Entry[] table = new Entry[1 << BITS];

    private BaseHeights(NoiseRouter router) {
        this.router = router;
    }

    /** The table for this world's noise, a fresh one if its router changed since. */
    public static BaseHeights of(RandomState random) {
        NoiseRouter router = random.router();
        BaseHeights h = BY_STATE.get(random);
        if (h == null || h.router != router) {
            h = new BaseHeights(router);
            BY_STATE.put(random, h);
        }
        return h;
    }

    /** The heightmap and the level's height range, which with the column fix the answer. */
    public static long key(Heightmap.Types type, LevelHeightAccessor level) {
        return (long) level.getMinBuildHeight() << 32 | (long) level.getHeight() << 8 | type.ordinal();
    }

    private static int index(int x, int z, long key) {
        return (x * 0x9E3779B1 ^ z * 0x85EBCA6B ^ (int) (key ^ key >>> 32) * 0xC2B2AE35) * 0x9E3779B9 >>> SHIFT;
    }

    /** The kept height of this column, or {@code Integer.MIN_VALUE} when none is kept. */
    public int get(int x, int z, long key) {
        Entry e = table[index(x, z, key)];
        return e != null && e.x == x && e.z == z && e.key == key ? e.height : Integer.MIN_VALUE;
    }

    public void put(int x, int z, long key, int height) {
        table[index(x, z, key)] = new Entry(x, z, key, height);
    }
}
