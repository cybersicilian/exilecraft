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

    private static void assertGraded(int[] way, int grade) {
        for (int k = 1; k < way.length; k++) {
            assertTrue(Math.abs(way[k] - way[k - 1]) <= grade, "a step of " + (way[k] - way[k - 1]) + " at " + k);
        }
    }
}
