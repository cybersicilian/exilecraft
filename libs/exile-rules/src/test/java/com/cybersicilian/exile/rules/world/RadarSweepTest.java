package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class RadarSweepTest {
    @Test
    void findsTheNearestNestsInReachNearestFirst() {
        List<int[]> nests = List.of(new int[] {100, 0}, new int[] {-20, 0}, new int[] {0, 300}, new int[] {0, 50});
        List<RadarSweep.Blip> found = RadarSweep.nearest(0.5, 0.5, nests, 112, 3);
        assertEquals(3, found.size(), "the nest 300 blocks off is past 7 chunks");
        assertEquals(1, found.get(0).index());
        assertEquals(20, found.get(0).distance(), 1e-9);
        assertEquals(3, found.get(1).index());
        assertEquals(0, found.get(2).index());
    }

    @Test
    void showsNoMoreThanItsLimit() {
        List<int[]> nests = List.of(new int[] {1, 0}, new int[] {2, 0}, new int[] {3, 0}, new int[] {4, 0});
        assertEquals(2, RadarSweep.nearest(0, 0, nests, 112, 2).size());
        assertTrue(RadarSweep.nearest(0, 0, nests, 112, 0).isEmpty());
        assertTrue(RadarSweep.nearest(0, 0, List.of(), 112, 3).isEmpty());
    }

    @Test
    void theCuePointsTheWayToWalk() {
        double[] east = RadarSweep.pointer(0.5, 0.5, 80, 0, 4);
        assertEquals(4, east[0], 1e-9);
        assertEquals(0, east[1], 1e-9);
        double[] north = RadarSweep.pointer(0.5, 0.5, 0, -60, 4);
        assertEquals(0, north[0], 1e-9);
        assertEquals(-4, north[1], 1e-9);
        assertArrayEquals(new double[] {0, 0}, RadarSweep.pointer(0.5, 0.5, 0, 0, 4), "a nest underfoot");
    }

    @Test
    void theDialFillsAsTheNestNears() {
        assertEquals(1, RadarSweep.closeness(0, 112), 1e-9);
        assertEquals(0.5, RadarSweep.closeness(56, 112), 1e-9);
        assertEquals(0, RadarSweep.closeness(200, 112), 1e-9);
        assertEquals(0, RadarSweep.closeness(10, 0), 1e-9);
    }
}
