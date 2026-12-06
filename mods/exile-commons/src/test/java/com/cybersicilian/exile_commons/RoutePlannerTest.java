package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.SurfaceMetric;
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

    /**
     * Ground where east-west steps beyond 40 blocks from z = 0 cover a third of their map length, as along the rim of
     * the overworld's sphere map, and every other step its full length.
     */
    private static final SurfaceMetric SQUEEZED = new SurfaceMetric() {
        public double step(double x, double z, double dx, double dz) {
            double k = Math.min(k(z), k(z + dz));
            return Math.hypot(k * dx, dz);
        }

        public double distance(double ax, double az, double bx, double bz) {
            return Math.hypot((bx - ax) / 3, bz - az); // a lower bound: no step is shorter than this
        }
    };

    private static double k(double z) {
        return Math.abs(z) >= 40 ? 1 / 3.0 : 1;
    }

    @Test
    void theFlatMetricPlansTheSameRoadAsBefore() {
        Route plain = RoutePlanner.plan(0, 0, 400, 0, flat(), 42L);
        Route flat = RoutePlanner.plan(0, 0, 400, 0, flat(), SurfaceMetric.FLAT, 42L);
        assertArrayEquals(plain.flat(), flat.flat());
    }

    @Test
    void stepsCountTheGroundTheMapStandsFor() {
        // 800 map blocks east at z = 0 cost 800; out 40, along at a third and back costs about 350, so the road goes out.
        Route squeezed = RoutePlanner.plan(0, 0, 800, 0, flat(), SQUEEZED, 7L);
        assertTrue(maxOff(squeezed) >= 40, "it takes the shorter ground: " + maxOff(squeezed));
        assertEquals(800, squeezed.x(squeezed.size() - 1));
        assertTrue(maxOff(RoutePlanner.plan(0, 0, 800, 0, flat(), 7L)) < 40, "on flat ground it keeps near the line");
    }

    /** Water across the whole map between {@code from} and {@code to} on x, flat land elsewhere. */
    private static RoutePlanner.Terrain water(int from, int to) {
        return new RoutePlanner.Terrain() {
            public int height(int x, int z) {
                return 64;
            }

            public boolean water(int x, int z) {
                return x >= from && x < to;
            }
        };
    }

    /** #1950: a route over more water than a river is open sea; a river is bridged; the planner can't avoid a strait. */
    @Test
    void aRouteOverTheSeaIsReadAsOpenSea() {
        Route straight = Route.straight(0, 0, 400, 0);
        assertTrue(RoutePlanner.crossesSea(straight, water(100, 300)), "200 blocks of sea");
        assertFalse(RoutePlanner.crossesSea(straight, water(100, 120)), "a 20-block river is bridged");
        assertFalse(RoutePlanner.crossesSea(straight, flat()));
        Route planned = RoutePlanner.plan(0, 0, 400, 0, water(100, 300), 7L);
        assertTrue(RoutePlanner.crossesSea(planned, water(100, 300)), "the strait runs past the search on both sides");
    }
}
