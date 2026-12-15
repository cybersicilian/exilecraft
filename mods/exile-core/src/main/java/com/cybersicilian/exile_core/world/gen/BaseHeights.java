package com.cybersicilian.exile_core.world.gen;

import com.google.common.collect.MapMaker;
import java.util.Arrays;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Remembered answers of the noise generator's {@code getBaseHeight} (docs/performance.md § Chunk generation). Each call
 * builds a one-column noise chunk, wraps the whole router for it and scans the column from the top; structure starts
 * ask it again and again for the same columns (a jigsaw piece's target for every candidate and turn, a start's four
 * corners, landmark floors, a town's footprints read every two blocks for water). The answer is a pure function of the
 * column, the heightmap, the level's height range and the world's noise, so a kept answer is the one the scan would give.
 *
 * <p>One scan answers every heightmap ({@link Scan}): it reads down to the first block that blocks motion (the ocean
 * floor), and every other heightmap's first block is at or above that one. So a town asking a column for its surface
 * and whether it is under water (two heightmaps) scans it once, not twice.
 *
 * <p>One table per RandomState (weakly held), dropped when its router is replaced (the globe moves a layer's router
 * onto its ball after the state is made). Direct-mapped and shared by the worker threads without locks: an entry is
 * immutable and published whole, so a reader sees a whole entry or an older one, and a miss just scans. Off with
 * {@code -Dexile.baseHeightCache=false}, the switch to try first if a structure ever stands at a height its terrain
 * didn't give it.
 */
public final class BaseHeights {
    public static final boolean ON = !"false".equals(System.getProperty("exile.baseHeightCache"));
    /** An answer not known: the scan stopped above where this heightmap's first block would be. */
    public static final int UNKNOWN = Integer.MIN_VALUE;

    /** 65,536 columns per world noise, about 4 MiB: a town's water scans alone read a few thousand. */
    private static final int BITS = 16;
    private static final int SHIFT = 32 - BITS;
    private static final Heightmap.Types[] TYPES = Heightmap.Types.values();
    private static final ConcurrentMap<RandomState, BaseHeights> BY_STATE = new MapMaker().weakKeys().makeMap();

    private record Entry(int x, int z, long range, int[] heights) {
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

    /** The level's height range, which with the column and the heightmap fixes the answer. */
    public static long range(LevelHeightAccessor level) {
        return (long) level.getMinBuildHeight() << 32 | (level.getHeight() & 0xffffffffL);
    }

    private static int index(int x, int z, long range) {
        return (x * 0x9E3779B1 ^ z * 0x85EBCA6B ^ (int) (range ^ range >>> 32) * 0xC2B2AE35) * 0x9E3779B9 >>> SHIFT;
    }

    /** The kept height of this column for this heightmap, or {@link #UNKNOWN}. */
    public int get(int x, int z, long range, Heightmap.Types type) {
        Entry e = table[index(x, z, range)];
        return e != null && e.x == x && e.z == z && e.range == range ? e.heights[type.ordinal()] : UNKNOWN;
    }

    public void put(int x, int z, long range, int[] heights) {
        table[index(x, z, range)] = new Entry(x, z, range, heights);
    }

    /**
     * Hears a column's blocks from the top down, one per y, and notes where each heightmap's first block is, as
     * {@code getBaseHeight} answers it (the y above that block). {@link #test} says stop at the first block that
     * blocks motion: no heightmap's first block lies below it.
     */
    public static final class Scan implements java.util.function.Predicate<BlockState> {
        private final int[] heights = new int[TYPES.length];
        private int y;
        private int left = TYPES.length;

        /** @param top the y of the first block the scan hears */
        public Scan(int top) {
            Arrays.fill(heights, UNKNOWN);
            this.y = top;
        }

        @Override
        public boolean test(BlockState state) {
            for (int t = 0; t < TYPES.length; t++) {
                if (heights[t] == UNKNOWN && TYPES[t].isOpaque().test(state)) {
                    heights[t] = y + 1;
                    left--;
                }
            }
            y--;
            return state.blocksMotion() || left == 0;
        }

        /** Every heightmap's answer; those whose block wasn't met get {@code floor} when the scan reached the bottom. */
        public int[] heights(boolean reachedBottom, int floor) {
            if (reachedBottom) {
                for (int t = 0; t < heights.length; t++) {
                    if (heights[t] == UNKNOWN) heights[t] = floor;
                }
            }
            return heights;
        }
    }
}
