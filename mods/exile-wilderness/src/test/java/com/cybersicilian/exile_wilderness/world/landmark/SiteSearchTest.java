package com.cybersicilian.exile_wilderness.world.landmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The pruned search picks exactly the spot the plain one did (same seed, same landmarks), with fewer height reads. */
class SiteSearchTest {
    /** A seeded rolling field with lakes: ground from a few waves plus noise, water standing up to a level. */
    private static final class Field implements SiteSearch.Ground {
        final long seed;
        final int water;
        final int roughness;
        /** Columns read: a real world scans a column once for both heights (BaseHeights), so each counts once. */
        final Set<Long> columns = new HashSet<>();

        Field(long seed, int water, int roughness) {
            this.seed = seed;
            this.water = water;
            this.roughness = roughness;
        }

        @Override
        public int floor(int x, int z) {
            columns.add((long) x << 32 | (z & 0xffffffffL));
            return ground(x, z);
        }

        @Override
        public int surface(int x, int z) {
            columns.add((long) x << 32 | (z & 0xffffffffL));
            return Math.max(ground(x, z), water);
        }

        int ground(int x, int z) {
            long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
            h ^= h >>> 33;
            h *= 0xFF51AFD7ED558CCDL;
            h ^= h >>> 33;
            int jitter = (int) Math.floorMod(h, (long) roughness + 1);
            double waves = 12 * Math.sin((x + seed % 97) / 37.0) + 9 * Math.cos((z - seed % 89) / 23.0);
            return 64 + (int) Math.round(waves) + jitter;
        }
    }

    /** The search as it stood before: every probe reads both heights, the slope reads nine. */
    private static SiteSearch.Site plain(int midX, int midZ, int wetDepth, int maxSlope, int reach, SiteSearch.Ground g) {
        SiteSearch.Site best = null;
        int bestY = Integer.MIN_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = midX + dx * 12;
                int z = midZ + dz * 12;
                int y = g.floor(x, z);
                int surface = g.surface(x, z);
                if (surface - y > wetDepth) {
                    continue;
                }
                int score = wetDepth > 0 ? -(surface - y) * 64 + y : y;
                if (score > bestY && (maxSlope == 0 || slope(g, x, z, reach, y) <= maxSlope)) {
                    bestY = score;
                    best = new SiteSearch.Site(x, surface, z);
                }
            }
        }
        return best;
    }

    private static int slope(SiteSearch.Ground g, int x, int z, int reach, int y) {
        int worst = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                worst = Math.max(worst, Math.abs(g.floor(x + dx * reach, z + dz * reach) - y));
            }
        }
        return worst;
    }

    @Test
    void picksTheSameSpotAsThePlainSearch() {
        Random r = new Random(1384);
        int[][] sitings = {{0, 0, 6}, {0, 2, 3}, {0, 2, 7}, {3, 0, 5}, {1, 0, 9}, {0, 0, 40}};
        long plainReads = 0;
        long prunedReads = 0;
        for (int trial = 0; trial < 4000; trial++) {
            int[] s = sitings[trial % sitings.length];
            Field a = new Field(r.nextLong(), 58 + r.nextInt(16), r.nextInt(6));
            Field b = new Field(a.seed, a.water, a.roughness);
            int midX = r.nextInt(200000) - 100000;
            int midZ = r.nextInt(200000) - 100000;
            assertEquals(plain(midX, midZ, s[0], s[1], s[2], a), SiteSearch.find(midX, midZ, s[0], s[1], s[2], b),
                    "trial " + trial);
            plainReads += a.columns.size();
            prunedReads += b.columns.size();
        }
        // About 38% fewer reads on this field (25 ground reads stay; the surface and slope reads mostly go).
        assertTrue(prunedReads * 3 < plainReads * 2, "pruned " + prunedReads + " vs plain " + plainReads);
    }

    @Test
    void readsNoSlopeWhereNoSpotWouldHoldTheStart() {
        Field f = new Field(11, 0, 3);
        SiteSearch.Spots spots = SiteSearch.spots(0, 0, 0, f);
        assertFalse(spots.any((x, floor, surface, z) -> false));
        assertEquals(25, f.columns.size());
        assertTrue(spots.any((x, floor, surface, z) -> x == 24 && z == 24));
        assertEquals(SiteSearch.find(0, 0, 0, 2, 6, f), spots.best(2, 6, f));
    }

    @Test
    void givesUpUnderDeepWater() {
        Field sea = new Field(7, 400, 0);
        assertNull(SiteSearch.find(0, 0, 0, 0, 6, sea));
        assertNull(SiteSearch.find(0, 0, 3, 0, 6, sea));
    }

    @Test
    void aStiltKindPrefersDryGroundThenShallowWater() {
        // Ground rises east; water stands at 70. Probes at x = 12 (4 deep) and x = 24 (dry) are shallow enough; the
        // dry one wins, the first of its column (z = -24) on the tie.
        SiteSearch.Ground g = new SiteSearch.Ground() {
            @Override
            public int floor(int x, int z) {
                return 60 + x / 2;
            }

            @Override
            public int surface(int x, int z) {
                return Math.max(floor(x, z), 70);
            }
        };
        SiteSearch.Site s = SiteSearch.find(0, 0, 5, 0, 5, g);
        assertEquals(24, s.x());
        assertEquals(-24, s.z());
    }
}
