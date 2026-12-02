package com.cybersicilian.exile_wilderness.world.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A floating island's form (docs/welkin.md, "Floating islands"): solid in the middle, bounded, hanging, banked. */
class IslandShapeTest {
    private static final long[] SEEDS = {1L, 42L, -7L, 0x5EEDL, 123456789L};

    @Test
    void theCentreIsInsideAndNothingPassesTheExtent() {
        for (long seed : SEEDS) {
            for (int r : new int[] {5, 12, 24, 36}) {
                IslandShape s = new IslandShape(seed, r, r);
                assertTrue(s.inside(0, 0));
                int e = s.extent();
                for (int x = -e - 4; x <= e + 4; x++) {
                    for (int z = -e - 4; z <= e + 4; z++) {
                        if (Math.max(Math.abs(x), Math.abs(z)) > e) {
                            assertFalse(s.inside(x, z), "seed " + seed + " r " + r + " at " + x + "," + z);
                        }
                    }
                }
            }
        }
    }

    @Test
    void anIslandIsRoughlyAsBigAsItsRadius() {
        for (long seed : SEEDS) {
            IslandShape s = new IslandShape(seed, 24, 18);
            int cells = 0;
            int e = s.extent();
            for (int x = -e; x <= e; x++) {
                for (int z = -e; z <= e; z++) {
                    cells += s.inside(x, z) ? 1 : 0;
                }
            }
            double disc = Math.PI * 24 * 24;
            assertTrue(cells > disc * 0.7 && cells < disc * 1.4, "area " + cells + " for seed " + seed);
        }
    }

    @Test
    void theUndersideHangsDeepestUnderTheMiddleAndStaysInItsBox() {
        for (long seed : SEEDS) {
            IslandShape s = new IslandShape(seed, 24, 18);
            double middle = 0;
            double edge = 0;
            int nm = 0;
            int ne = 0;
            int e = s.extent();
            for (int x = -e; x <= e; x++) {
                for (int z = -e; z <= e; z++) {
                    if (!s.inside(x, z)) {
                        continue;
                    }
                    int b = s.bottom(x, z);
                    int t = s.top(x, z);
                    assertTrue(b >= 2 && b <= s.maxBelow(), "bottom " + b);
                    assertTrue(t >= -1 && t <= s.maxAbove(), "top " + t);
                    if (s.reach(x, z) < 0.3) {
                        middle += b;
                        nm++;
                    } else if (s.reach(x, z) > 0.8) {
                        edge += b;
                        ne++;
                    }
                }
            }
            assertTrue(middle / nm > 2 * edge / ne, "seed " + seed);
        }
    }

    @Test
    void theSameSeedDrawsTheSameIsland() {
        IslandShape a = new IslandShape(99, 20, 15);
        IslandShape b = new IslandShape(99, 20, 15);
        for (int x = -30; x <= 30; x += 3) {
            for (int z = -30; z <= 30; z += 3) {
                assertEquals(a.reach(x, z), b.reach(x, z));
                if (a.inside(x, z)) {
                    assertEquals(a.top(x, z), b.top(x, z));
                    assertEquals(a.bottom(x, z), b.bottom(x, z));
                }
            }
        }
    }

    @Test
    void aLakeThatFitsHasABankAllRound() {
        for (long seed : SEEDS) {
            IslandShape s = new IslandShape(seed, 24, 18);
            int r = 12;
            while (r >= 2 && !IslandShape.Lake.fits(s, 0, 0, r)) {
                r--;
            }
            assertTrue(r >= 4, "a sky lake of some size fits seed " + seed);
            IslandShape.Lake lake = new IslandShape.Lake(0, 0, r, 5, 0);
            int e = s.extent();
            for (int x = -e; x <= e; x++) {
                for (int z = -e; z <= e; z++) {
                    if (lake.depthAt(s, x, z) == 0) {
                        continue;
                    }
                    // Every water column's four neighbours are island, and none of them is the rim step.
                    for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        int nx = x + d[0];
                        int nz = z + d[1];
                        assertTrue(s.inside(nx, nz), "water at the edge, seed " + seed);
                        assertTrue(lake.depthAt(s, nx, nz) > 0 || s.top(nx, nz) >= 0, "a bank lower than the water");
                    }
                }
            }
        }
    }
}
