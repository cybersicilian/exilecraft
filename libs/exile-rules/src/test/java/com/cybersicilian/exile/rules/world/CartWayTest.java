package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Levels in half blocks, a slab's step at most a cell. */
class CartWayTest {
    @Test
    void levelLandIsLevelWay() {
        int[] land = new int[30];
        Arrays.fill(land, 40);
        assertArrayEquals(land, CartWay.profile(land, 40, 1));
    }

    @Test
    void aStepIsEasedHalfCutAndHalfBuiltUp() {
        int[] land = new int[20];
        Arrays.fill(land, 10, 20, 10); // a ten-high step at cell 10
        int[] way = CartWay.profile(land, 0, 1);
        assertEquals(0, way[0], "pinned at the threshold");
        assertEquals(4, way[9], "built up before the step");
        assertEquals(5, way[10], "cut into it after");
        assertEquals(10, way[19], "and back on the land");
        assertGraded(way, 1);
    }

    @Test
    void theWayLeavesThePinNoFasterThanTheGrade() {
        int[] land = new int[40];
        Arrays.fill(land, 20);
        int[] way = CartWay.profile(land, 0, 1);
        assertEquals(5, way[5]);
        assertEquals(20, way[25], "it reaches the land and stays on it");
        assertGraded(way, 1);
    }

    @Test
    void steepLandStillGivesAGradedWay() {
        int[] land = new int[30];
        for (int k = 0; k < land.length; k++) {
            land[k] = 3 * k - (k % 4) * 5; // rough and steep
        }
        int[] way = CartWay.profile(land, 0, 2);
        assertEquals(0, way[0]);
        assertGraded(way, 2);
    }

    @Test
    void aGradeUnderOneIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> CartWay.profile(new int[3], 0, 0));
    }

    // ---- ramped: whole blocks, every change of level one ramp of four cells

    @Test
    void levelLandTakesNoRamps() {
        int[] land = new int[30];
        Arrays.fill(land, 64);
        for (CartWay.Cell c : CartWay.ramped(land, 64, 4, null)) {
            assertEquals(new CartWay.Cell(64, 0, 0), c);
        }
    }

    @Test
    void aRiseIsClimbedOnOneRampOfFour() {
        int[] land = new int[20];
        Arrays.fill(land, 10, 20, 1); // a block's step at cell 10
        CartWay.Cell[] way = CartWay.ramped(land, 0, 4, null);
        assertRamped(way, 0, 4);
        assertEquals(1, way[19].floor(), "on the land after it");
        assertEquals(1, Arrays.stream(way).filter(c -> c.piece() == 4).count(), "one ramp");
        int foot = indexOf(way, 1);
        assertTrue(foot >= 6 && foot <= 10, "it eases the step, half before and half after: foot at " + foot);
        assertEquals(1, way[foot].climb());
    }

    @Test
    void aFallIsRampedTopFirst() {
        int[] land = new int[24];
        Arrays.fill(land, 12, 24, -2);
        CartWay.Cell[] way = CartWay.ramped(land, 0, 4, null);
        assertRamped(way, 0, 4);
        assertEquals(-2, way[23].floor());
        int k = indexOf(way, 4);
        assertEquals(-1, way[k].climb(), "it climbs back toward the door");
        assertEquals(-1, way[k].floor(), "a ramp down sits on the lower floor");
    }

    @Test
    void noRampCoversALevelRow() {
        int[] land = new int[30];
        for (int k = 0; k < land.length; k++) {
            land[k] = k / 3; // a long slope, steeper than the ramps
        }
        boolean[] level = new boolean[30];
        level[12] = level[20] = true;
        CartWay.Cell[] way = CartWay.ramped(land, 0, 4, level);
        assertRamped(way, 0, 4);
        assertFalse(way[12].ramp());
        assertFalse(way[20].ramp());
    }

    @Test
    void freeOfLevelRowsALongSlopeClimbsARampEveryFourCells() {
        int[] land = new int[48];
        for (int k = 0; k < land.length; k++) {
            land[k] = k / 3; // 16 blocks over 48 cells, steeper than the ramps
        }
        CartWay.Cell[] way = CartWay.ramped(land, 0, 4, null);
        assertRamped(way, 0, 4);
        CartWay.Cell last = way[way.length - 1];
        assertEquals(12, last.floor() + Math.max(last.climb(), 0), "twelve ramps, back to back");
    }

    @Test
    void whatStandsBesideTheWayIsSeatedWhereItIsLevel() {
        int[] land = new int[30];
        Arrays.fill(land, 15, 30, 1);
        CartWay.Cell[] way = CartWay.ramped(land, 0, 4, null);
        int foot = indexOf(way, 1);
        int k = CartWay.nearestLevel(way, foot + 1, 8, 1, x -> true);
        assertTrue(k >= 0, "a level seat near the ramp");
        for (int c = k - 1; c <= k + 1; c++) {
            assertFalse(way[c].ramp(), "level at " + c);
        }
        assertTrue(Math.abs(k - (foot + 1)) <= 4, "the nearest one: " + k);
        assertEquals(-1, CartWay.nearestLevel(way, 10, 8, 1, x -> false), "none it may take");
    }

    @Test
    void aRunUnderOneIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> CartWay.ramped(new int[3], 0, 0, null));
    }

    private static int indexOf(CartWay.Cell[] way, int piece) {
        for (int k = 0; k < way.length; k++) {
            if (way[k].piece() == piece) {
                return k;
            }
        }
        return -1;
    }

    /** Pinned to start; every ramp whole, its pieces in order; the floor changes only across a ramp. */
    private static void assertRamped(CartWay.Cell[] way, int start, int run) {
        int walk = start; // the floor the way is walked on before cell k
        for (int k = 0; k < way.length; ) {
            CartWay.Cell c = way[k];
            if (!c.ramp()) {
                assertEquals(walk, c.floor(), "a step at " + k);
                k++;
                continue;
            }
            assertTrue(k + run <= way.length, "a ramp cut short at " + k);
            for (int i = 0; i < run; i++) {
                CartWay.Cell r = way[k + i];
                assertEquals(c.climb(), r.climb());
                assertEquals(c.floor(), r.floor());
                assertEquals(c.climb() > 0 ? i + 1 : run - i, r.piece(), "piece " + i + " at " + k);
            }
            assertEquals(c.climb() > 0 ? walk : walk - 1, c.floor());
            walk += c.climb();
            k += run;
        }
    }

    private static void assertGraded(int[] way, int grade) {
        for (int k = 1; k < way.length; k++) {
            assertTrue(Math.abs(way[k] - way[k - 1]) <= grade, "a step of " + (way[k] - way[k - 1]) + " at " + k);
        }
    }
}
