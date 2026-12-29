package com.cybersicilian.exile_wilderness.world.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.SplittableRandom;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/**
 * A floating island's form (docs/welkin.md, "Floating islands"): one piece, bounded, hanging deepest in the middle,
 * its water held everywhere but where its stream pours over the rim, its aerie on level ground.
 */
class IslandShapeTest {
    private static final long[] SEEDS = {1L, 42L, -7L, 0x5EEDL, 123456789L};
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    @Test
    void theCentreIsInsideAndNothingPassesTheExtent() {
        for (long seed : SEEDS) {
            for (int r : new int[] {5, 12, 24, 36}) {
                IslandShape s = new IslandShape(seed, r, r);
                assertTrue(s.inside(0, 0));
                int e = s.extent();
                for (int x = -e - 4; x <= e + 4; x++) {
                    for (int z = -e - 4; z <= e + 4; z++) {
                        if (Math.max(Math.abs(x), Math.abs(z)) > e - 2) {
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
            assertTrue(cells > disc * 0.6 && cells < disc * 1.5, "area " + cells + " for seed " + seed);
        }
    }

    @Test
    void anIslandIsOnePieceWithNoStrayColumns() {
        for (long seed : SEEDS) {
            for (int r : new int[] {4, 9, 30}) {
                IslandShape s = new IslandShape(seed, r, r);
                int e = s.extent();
                int all = 0;
                for (int x = -e; x <= e; x++) {
                    for (int z = -e; z <= e; z++) {
                        all += s.inside(x, z) ? 1 : 0;
                    }
                }
                assertEquals(all, reachable(s, e), "stray columns, seed " + seed + " r " + r);
            }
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
                    assertTrue(b >= 2 && b + IslandShape.HANG <= s.maxBelow(), "bottom " + b);
                    assertTrue(t >= 1 && t <= s.maxAbove(), "top " + t);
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
    void theUndersideHasNoSpikes() {
        for (long seed : SEEDS) {
            IslandShape s = new IslandShape(seed, 30, 22);
            int e = s.extent();
            for (int x = -e; x <= e; x++) {
                for (int z = -e; z <= e; z++) {
                    if (!s.inside(x, z)) {
                        continue;
                    }
                    // A column hanging well below all four neighbours is a spike: the old pincushion.
                    int b = s.bottom(x, z);
                    int deepest = 0;
                    for (int[] d : SIDES) {
                        deepest = Math.max(deepest, s.inside(x + d[0], z + d[1]) ? s.bottom(x + d[0], z + d[1]) : 0);
                    }
                    assertTrue(b - deepest <= 4, "a spike at " + x + "," + z + " seed " + seed);
                }
            }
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
    void aLakeAndItsStreamAreHeldEverywhereButTheLip() {
        for (long seed : SEEDS) {
            for (int heading : new int[] {0, 75, 200, 310}) {
                IslandShape base = new IslandShape(seed, 24, 18);
                int r = 12;
                while (r >= 2 && !IslandShape.Lake.fits(base, 0, 0, r)) {
                    r--;
                }
                assertTrue(r >= 4, "a sky lake of some size fits seed " + seed);
                IslandShape s = base.with(new IslandShape.Lake(0, 0, r, 5, heading), null);
                int lips = 0;
                int e = s.extent();
                for (int x = -e; x <= e; x++) {
                    for (int z = -e; z <= e; z++) {
                        if (!s.inside(x, z) || s.water(x, z) == 0) {
                            continue;
                        }
                        assertEquals(0, s.top(x, z));
                        boolean lip = s.lip(x, z);
                        lips += lip ? 1 : 0;
                        for (int[] d : SIDES) {
                            int nx = x + d[0];
                            int nz = z + d[1];
                            if (!s.inside(nx, nz)) {
                                assertTrue(lip, "water spills off the rim away from the lip, seed " + seed);
                            } else {
                                assertTrue(s.water(nx, nz) > 0 || s.top(nx, nz) >= 1, "a bank lower than the water");
                            }
                        }
                    }
                }
                assertTrue(lips > 0, "the stream reaches the rim, seed " + seed + " heading " + heading);
            }
        }
    }

    @Test
    void anAerieStandsOnLevelGround() {
        for (long seed : SEEDS) {
            IslandShape s = new IslandShape(seed, 28, 21).with(null, new IslandShape.Pad(5, -3, 5));
            int pad = s.padTop();
            assertTrue(pad >= 1 && pad <= s.maxAbove(), "pad " + pad);
            for (int x = 0; x <= 10; x++) {
                for (int z = -8; z <= 2; z++) {
                    assertEquals(pad, s.top(x, z), "pad at " + x + "," + z + " seed " + seed);
                }
            }
        }
    }

    /** Columns inside the island that a walk from its centre reaches, stepping side to side. */
    private static int reachable(IslandShape s, int e) {
        boolean[][] seen = new boolean[2 * e + 1][2 * e + 1];
        ArrayDeque<int[]> open = new ArrayDeque<>();
        open.add(new int[] {0, 0});
        seen[e][e] = true;
        int n = 0;
        while (!open.isEmpty()) {
            int[] c = open.poll();
            n++;
            for (int[] d : SIDES) {
                int x = c[0] + d[0];
                int z = c[1] + d[1];
                if (Math.abs(x) <= e && Math.abs(z) <= e && !seen[x + e][z + e] && s.inside(x, z)) {
                    seen[x + e][z + e] = true;
                    open.add(new int[] {x, z});
                }
            }
        }
        return n;
    }

    /** docs/sky-life.md: starmoss clumps under some of the hanging rock, never all of it, never off the island. */
    @Test
    void starmossClumpsUnderSomeOfTheRock() {
        for (long seed : SEEDS) {
            IslandShape s = new IslandShape(seed, 24, 18);
            int e = s.extent(), under = 0, moss = 0;
            for (int x = -e; x <= e; x++) {
                for (int z = -e; z <= e; z++) {
                    if (!s.inside(x, z)) continue;
                    if (s.bottom(x, z) >= 3) under++;
                    if (s.starmoss(x, z)) moss++;
                }
            }
            assertTrue(moss > 0, "seed " + seed + ": some starmoss");
            assertTrue(moss < under / 2, "seed " + seed + ": " + moss + " of " + under + " is too much");
        }
    }

    /** docs/sky-life.md: updrafts rise just off the rim, on one side only. */
    @Test
    void updraftsRiseOffOneSideOfTheRim() {
        for (long seed : SEEDS) {
            IslandShape s = new IslandShape(seed, 24, 18);
            int e = s.extent(), n = 0;
            double sx = 0, sz = 0;
            for (int x = -e; x <= e; x++) {
                for (int z = -e; z <= e; z++) {
                    if (!s.updraft(x, z)) continue;
                    n++;
                    sx += x;
                    sz += z;
                    assertFalse(s.inside(x, z), "an updraft stands in the open");
                    boolean beside = false;
                    for (int[] d : SIDES) beside |= s.inside(x + d[0], z + d[1]);
                    assertTrue(beside, "an updraft stands beside the rim");
                }
            }
            assertTrue(n >= 2, "seed " + seed + ": a few updrafts, got " + n);
            for (int x = -e; x <= e; x++) {
                for (int z = -e; z <= e; z++) {
                    if (s.updraft(x, z)) assertTrue(x * sx + z * sz > 0, "seed " + seed + ": all on one side");
                }
            }
        }
    }

    /** #3767: natural grass rounds the heading; lift can lie to either side of its ray. */
    @Test
    void updraftsFollowTheNaturalGrassHeadingAcrossMajorIslands() {
        SplittableRandom seeds = new SplittableRandom(0xBC27L);
        boolean left = false, right = false, missedRay = false;
        boolean[] headings = new boolean[4];
        for (int radius = 20; radius <= 36; radius++) {
            for (int sample = 0; sample < 24; sample++) {
                long seed = seeds.nextLong();
                IslandShape s = new IslandShape(seed, radius, Math.round(radius * 0.75f));
                Direction heading = s.lean();
                int hx = heading.getStepX(), hz = heading.getStepZ();
                headings[heading.get2DDataValue()] = true;
                int count = 0;
                boolean onRay = false;
                int e = s.extent() + 1;
                for (int x = -e; x <= e; x++) {
                    for (int z = -e; z <= e; z++) {
                        if (!s.updraft(x, z)) continue;
                        String where = "seed " + seed + " radius " + radius + " at " + x + "," + z;
                        assertTrue(x * hx + z * hz > 0, where + " must be forward of grass");
                        int offset = hx * z - hz * x;
                        left |= offset < 0;
                        right |= offset > 0;
                        onRay |= offset == 0;
                        count++;
                    }
                }
                assertTrue(count > 0, "seed " + seed + " radius " + radius + " has candidates");
                missedRay |= !onRay;
            }
        }
        // Heading is generated in [0, pi), so north is not an attainable rounded direction.
        assertTrue(headings[Direction.EAST.get2DDataValue()]);
        assertTrue(headings[Direction.SOUTH.get2DDataValue()]);
        assertTrue(headings[Direction.WEST.get2DDataValue()]);
        assertTrue(left && right, "candidates occur on both sides of the grass ray");
        assertTrue(missedRay, "some islands have no candidate on the grass ray");
    }

    /** #3393: gnarled root tendrils hang under the islands' rock bellies, bounded inside HANG. */
    @Test
    void rootTendrilsHangWithinBoxUnderIslands() {
        for (long seed : SEEDS) {
            IslandShape s = new IslandShape(seed, 24, 18);
            int e = s.extent(), under = 0, tendrils = 0;
            for (int x = -e; x <= e; x++) {
                for (int z = -e; z <= e; z++) {
                    if (!s.inside(x, z)) continue;
                    if (s.bottom(x, z) >= 3) under++;
                    int len = s.rootTendril(x, z);
                    assertTrue(len >= 0 && len <= IslandShape.HANG, "seed " + seed + ": tendril " + len);
                    if (len > 0) tendrils++;
                }
            }
            assertTrue(tendrils > 0, "seed " + seed + ": some hanging root tendrils");
            assertTrue(tendrils < under / 2, "seed " + seed + ": " + tendrils + " of " + under + " is too dense");
        }
    }
}
