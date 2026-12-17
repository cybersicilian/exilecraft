package com.cybersicilian.exile.rules.district;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RoadGradeTest {
    /** No step more than one block, and changes at least a ramp apart. */
    private static void valid(int[] g) {
        int last = -100;
        for (int i = 1; i < g.length; i++) {
            int d = Math.abs(g[i] - g[i - 1]);
            assertTrue(d <= 1, "a step of " + d + " at " + i);
            if (d == 1) {
                assertTrue(i - last >= RoadGrade.RAMP, "changes " + (i - last) + " apart at " + i);
                last = i;
            }
        }
    }

    @Test
    void flatGroundStaysFlat() {
        int[] flat = new int[20];
        java.util.Arrays.fill(flat, 64);
        assertArrayEquals(flat, RoadGrade.grade(flat));
    }

    @Test
    void aTwoBlockRiseTakesTwoRampsAndEndsOnTheTop() {
        int[] ground = new int[20];
        for (int i = 0; i < 20; i++) ground[i] = i < 10 ? 64 : 66;
        int[] g = RoadGrade.grade(ground);
        valid(g);
        assertEquals(64, g[0]);
        assertEquals(66, g[19]);
        RoadGrade.Cell[] cells = RoadGrade.cells(g);
        long ramps = java.util.Arrays.stream(cells).filter(RoadGrade.Cell::ramp).count();
        assertEquals(2 * RoadGrade.RAMP, ramps);
        for (RoadGrade.Cell c : cells) if (c.ramp()) assertEquals(1, c.climb());
    }

    /** Why a road keeps its first plan ({@link Districts.District#plan}): planned again from itself, the climb moves. */
    @Test
    void aFinishedRoadPlannedAgainWouldMove() {
        int[] ground = new int[20];
        for (int i = 0; i < 20; i++) ground[i] = i < 9 ? 64 : 66;
        int[] g = RoadGrade.grade(ground);
        org.junit.jupiter.api.Assertions.assertFalse(java.util.Arrays.equals(g, RoadGrade.grade(g)));
    }

    @Test
    void aCliffIsCutAndFilledToTheSlope() {
        int[] ground = new int[24];
        for (int i = 0; i < 24; i++) ground[i] = i < 12 ? 60 : 68;
        int[] g = RoadGrade.grade(ground);
        valid(g);
        assertTrue(g[11] > 60 && g[12] < 68, "the cliff should be cut above and filled below");
    }

    @Test
    void aValleyKeepsItsRampsApart() {
        int[] ground = {70, 70, 70, 70, 70, 69, 69, 70, 70, 70, 70, 70, 70, 70, 70, 70};
        int[] g = RoadGrade.grade(ground);
        valid(g);
        RoadGrade.Cell[] cells = RoadGrade.cells(g);
        for (int i = 0; i + 1 < g.length; i++) {
            if (g[i + 1] > g[i]) for (int k = 0; k < RoadGrade.RAMP && i - k >= 0; k++) assertEquals(1, cells[i - k].climb());
        }
    }
}
