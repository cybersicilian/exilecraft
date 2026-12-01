package com.cybersicilian.exile.rules.command;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class VolleyAndWallTest {
    // --- volley ---

    @Test
    void everyArcherLoosesOnTheSameBeat() {
        int loosed = 0;
        for (long t = 1000; t < 1000 + Volley.BEAT * 4; t++) if (Volley.looses(t)) loosed++;
        assertEquals(4, loosed, "once a beat");
        assertTrue(Volley.looses(Volley.BEAT * 7L) && Volley.looses(0) && !Volley.looses(1));
    }

    @Test
    void aSpotPastReachIsRefused() {
        assertTrue(Volley.inReach(Volley.REACH, 0));
        assertTrue(!Volley.inReach(Volley.REACH, 1));
        assertTrue(Volley.aim(Volley.REACH + 1, 0, 0, Volley.SPEED).isEmpty());
    }

    @Test
    void theArrowComesDownOnTheSpotOnASteepArc() {
        double[][] spots = {{5, -1.5, 0}, {0, -1.5, 12}, {-10, -1.5, -10}, {24, -1.5, 0}, {8, -12, 3}, {6, 3, 6}};
        for (double[] s : spots) {
            double[] dir = Volley.aim(s[0], s[1], s[2], Volley.SPEED).orElseThrow(() -> new AssertionError("no arc to " + s[0] + "," + s[2]));
            double flat = Math.hypot(dir[0], dir[2]);
            assertEquals(1, Math.hypot(flat, dir[1]), 1e-9, "a unit vector");
            double degrees = Math.toDegrees(Math.atan2(dir[1], flat));
            assertTrue(degrees >= 45 - 1e-9, "steep: " + degrees);
            double d = Math.hypot(s[0], s[2]);
            assertEquals(d, Volley.landing(degrees, s[1], Volley.SPEED), 0.05, "lands on the spot");
            assertEquals(s[0] / d, dir[0] / flat, 1e-9, "towards the spot");
        }
    }

    @Test
    void aSpotUnderfootGetsTheSteepestArc() {
        double[] dir = Volley.aim(0.2, -1.5, 0, Volley.SPEED).orElseThrow();
        assertEquals(88, Math.toDegrees(Math.atan2(dir[1], Math.hypot(dir[0], dir[2]))), 1e-6);
    }

    @Test
    void aSpotTooHighToReachIsRefused() {
        assertTrue(Volley.aim(10, 40, 0, Volley.SPEED).isEmpty(), "an arrow never climbs 40 blocks at this speed");
    }

    // --- shield wall ---

    @Test
    void bearersStandInALineSquareToTheFacing() {
        List<int[]> south = ShieldWall.layout(3, 0, 0, 1);
        assertEquals(3, south.size());
        assertArrayEquals(new int[] {1, 0}, south.get(0));
        assertArrayEquals(new int[] {0, 0}, south.get(1));
        assertArrayEquals(new int[] {-1, 0}, south.get(2));
        for (int[] s : ShieldWall.layout(4, 0, 1, 0)) assertEquals(0, s[0], "facing east, the line runs north-south");
    }

    @Test
    void theRestFormUpInRanksBehindAsWideAsTheWall() {
        List<int[]> l = ShieldWall.layout(3, 5, 0, -1); // facing north: behind is +z
        assertEquals(8, l.size());
        for (int i = 3; i < 6; i++) assertEquals(1, l.get(i)[1], "first rank one block behind");
        for (int i = 6; i < 8; i++) assertEquals(2, l.get(i)[1], "the overflow a block further back");
        Set<String> seen = new HashSet<>();
        for (int[] s : l) assertTrue(seen.add(s[0] + "," + s[1]), "one unit per slot");
        assertEquals(1, Math.abs(l.get(6)[0] + l.get(7)[0]), "a short rank is centred");
    }

    @Test
    void aWallNeedsAHorizontalFacing() {
        assertThrows(IllegalArgumentException.class, () -> ShieldWall.layout(2, 0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> ShieldWall.layout(2, 0, 0, 0));
    }
}
