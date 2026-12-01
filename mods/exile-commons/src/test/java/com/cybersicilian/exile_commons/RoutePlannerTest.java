package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.RoutePlanner;
import org.junit.jupiter.api.Test;

class RoutePlannerTest {
    private static RoutePlanner.Terrain flat() {
        return new RoutePlanner.Terrain() {
            public int height(int x, int z) {
                return 64;
            }

            public boolean water(int x, int z) {
                return false;
            }
        };
    }

    /** The largest distance of any route point from the straight line between the ends (which run along z = 0). */
    private static double maxOff(Route r) {
        double m = 0;
        for (int i = 0; i < r.size(); i++) m = Math.max(m, Math.abs(r.z(i)));
        return m;
    }

    @Test
    void onFlatLandTheRoadWandersButKeepsItsEnds() {
        Route r = RoutePlanner.plan(0, 0, 400, 0, flat(), 42L);
        assertEquals(0, r.x(0));
        assertEquals(0, r.z(0));
        assertEquals(400, r.x(r.size() - 1));
        assertEquals(0, r.z(r.size() - 1));
        assertTrue(r.length() >= 400 && r.length() < 480, "a gentle wander, not a detour: " + r.length());
        assertTrue(maxOff(r) >= 6, "it bends on flat land too: " + maxOff(r));
        for (int i = 1; i < r.size(); i++) {
            double step = Math.hypot(r.x(i) - r.x(i - 1), r.z(i) - r.z(i - 1));
            assertTrue(step <= 8, "points stay about six blocks apart: " + step);
        }
    }

    @Test
    void theRoadGoesRoundAHill() {
        // A steep hill 40 blocks high centred on the straight line.
        RoutePlanner.Terrain hill = new RoutePlanner.Terrain() {
            public int height(int x, int z) {
                double d = Math.hypot(x - 200, z);
                return 64 + (int) Math.max(0, 40 - d * 0.8);
            }

            public boolean water(int x, int z) {
                return false;
            }
        };
        Route r = RoutePlanner.plan(0, 0, 400, 0, hill, 1L);
        double[] mid = r.at(r.fractionAt(200, 0));
        assertTrue(Math.hypot(mid[0] - 200, mid[1]) > 30, "skirts the summit");
    }

    @Test
    void theRoadSkirtsALakeButCrossesANarrowRiver() {
        RoutePlanner.Terrain lake = new RoutePlanner.Terrain() {
            public int height(int x, int z) {
                return 64;
            }

            public boolean water(int x, int z) {
                return Math.hypot(x - 200, z) < 60;
            }
        };
        Route around = RoutePlanner.plan(0, 0, 400, 0, lake, 1L);
        for (int i = 0; i < around.size(); i++) {
            assertFalse(Math.hypot(around.x(i) - 200, around.z(i)) < 50, "no point in the lake");
        }
        RoutePlanner.Terrain river = new RoutePlanner.Terrain() {
            public int height(int x, int z) {
                return 64;
            }

            public boolean water(int x, int z) {
                return x >= 196 && x < 204; // one cell wide, running north-south forever
            }
        };
        Route over = RoutePlanner.plan(0, 0, 400, 0, river, 1L);
        assertEquals(400, over.x(over.size() - 1), "it crosses (a bridge) rather than giving up");
        assertTrue(maxOff(over) < 120);
    }
}
