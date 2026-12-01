package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/**
 * What one region costs in terrain reads (#1420): every read on a real world is a biome or noise lookup, so the first
 * key in fresh country and the build of its region must stay within a fixed budget. Counted on RegionShapesTest's
 * country, from a cold start, over several seeds.
 */
class RegionCostTest {
    /** Counts every ground and height read a Terrain answers. */
    static final class Counted implements Terrain {
        final Terrain inner;
        final AtomicLong reads = new AtomicLong();

        Counted(Terrain inner) {
            this.inner = inner;
        }

        @Override
        public Ground ground(int x, int z) {
            reads.incrementAndGet();
            return inner.ground(x, z);
        }

        @Override
        public int height(int x, int z) {
            reads.incrementAndGet();
            return inner.height(x, z);
        }

        @Override
        public int seaLevel() {
            return inner.seaLevel();
        }
    }

    /**
     * Most reads for the first key in fresh country, and for then building its region. Measured when this landed:
     * a first key 59-147 thousand (its owner's claim and its neighbours' cost maps), a build under 40 thousand (its
     * own probes and its peak's climb). Before builds read only their own land, a build probed every site's claim
     * within 2,400 blocks: 89-172 thousand.
     */
    static final long KEY_BUDGET = 180_000;
    static final long BUILD_BUDGET = 50_000;

    @Test
    void oneRegionStaysWithinItsReadBudget() {
        for (long seed : new long[] {1L, 42L, 777L}) {
            for (int[] at : new int[][] {{10000, 10000}, {7000, 12000}, {12500, 8000}}) {
                Counted t = new Counted(RegionShapesTest.country());
                Regions r = new Regions(seed, GeoFixtures.grid(), t, 960, 9);
                Region.Key k = r.keyAt(at[0], at[1]);
                long key = t.reads.getAndSet(0);
                r.build(k, t, GeoFixtures.voices());
                long build = t.reads.get();
                assertTrue(key <= KEY_BUDGET, "seed " + seed + ": first key read " + key);
                assertTrue(build <= BUILD_BUDGET, "seed " + seed + ": build read " + build);
            }
        }
    }
}
