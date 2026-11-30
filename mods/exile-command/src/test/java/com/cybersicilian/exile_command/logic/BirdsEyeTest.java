package com.cybersicilian.exile_command.logic;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BirdsEyeTest {
    private static final double EPS = 1e-6;

    @Test
    void theCameraHangsAboveAndBehindItsFocus() {
        // Facing south (+z), tilted 45 degrees, 10 up: 10 back (north) and 10 above the point.
        double[] c = BirdsEye.camera(0, 64, 0, 0F, 45F, 10);
        assertEquals(0, c[0], EPS);
        assertEquals(74, c[1], EPS);
        assertEquals(-10, c[2], EPS);
        // Straight down: right over it.
        double[] top = BirdsEye.camera(5, 64, 5, 123F, 90F, 20);
        assertEquals(5, top[0], 1e-4);
        assertEquals(84, top[1], EPS);
        assertEquals(5, top[2], 1e-4);
    }

    @Test
    void panningFollowsTheFacingAndStaysInRange() {
        // Facing south: forward is +z, right is -x (west).
        double[] f = BirdsEye.pan(0, 0, 0F, 0, 5, 0, 0, 100);
        assertEquals(0, f[0], EPS);
        assertEquals(5, f[1], EPS);
        double[] r = BirdsEye.pan(0, 0, 0F, 5, 0, 0, 0, 100);
        assertEquals(-5, r[0], EPS);
        // Facing west (yaw 90): forward is -x, right is -z (north).
        double[] w = BirdsEye.pan(0, 0, 90F, 5, 5, 0, 0, 100);
        assertEquals(-5, w[0], EPS);
        assertEquals(-5, w[1], EPS);
        // Never past the range.
        double[] far = BirdsEye.pan(0, 0, 0F, 0, 500, 0, 0, 160);
        assertEquals(160, Math.hypot(far[0], far[1]), EPS);
    }

    @Test
    void liftAndPitchAreBounded() {
        assertEquals(BirdsEye.MIN_LIFT, BirdsEye.clampLift(1));
        assertEquals(BirdsEye.MAX_LIFT, BirdsEye.clampLift(1000));
        assertEquals(BirdsEye.MIN_PITCH, BirdsEye.clampPitch(0F));
        assertEquals(BirdsEye.MAX_PITCH, BirdsEye.clampPitch(120F));
    }

    @Test
    void theSightGridCoversTheRangeNearestFirst() {
        SightGrid g = new SightGrid(100, -50, 10, 2);
        assertEquals(11, g.size);
        int centre = g.cellAt(100, -50);
        assertTrue(centre >= 0);
        assertEquals(100, g.centreX(centre), 1.0);
        assertEquals(-1, g.cellAt(200, -50), "outside the grid");
        int corner = g.index(0, 0);
        assertEquals(SightGrid.HIDDEN, g.state(corner), "corners past the range are hidden for good");
        int[] first = g.next(1);
        assertEquals(centre, first[0], "the post's own cell is tested first");
        int all = g.inRange();
        g.next(all - 1);
        assertEquals(centre, g.next(1)[0], "then round again");
        assertTrue(g.set(centre, SightGrid.SEEN));
        assertFalse(g.set(centre, SightGrid.SEEN), "no change, no rebuild");
        assertTrue(g.seenAt(100, -50));
        assertEquals(-1, g.neighbour(corner, -1, 0), "no neighbour past the edge");
    }
}
