package com.cybersicilian.exile_command.role.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** A sky settlement's isle and its clear spot of sky (#3589). */
class SkyIsleTest {
    @Test
    void theTownsBoxIsAllGroundWithItsMarginToSpare() {
        SkyIsle isle = SkyIsle.fit(-30, -12, 50, 20, 12, 8, 420, 18, 77L);
        for (int x = -30 - 8; x <= 50 + 8; x++) {
            for (int z = -12 - 8; z <= 20 + 8; z++) assertTrue(isle.on(x, z), x + "," + z);
        }
        assertEquals(10, isle.cx());
        assertEquals(4, isle.cz());
    }

    @Test
    void theUndersideIsThinAtTheRimAndNeverPastItsDeepest() {
        SkyIsle isle = new SkyIsle(0, 0, 60, 44, 400, 30, 1234L);
        int deep = 0;
        for (int x = -80; x <= 80; x++) {
            for (int z = -80; z <= 80; z++) {
                int t = isle.thickness(x, z);
                if (!isle.on(x, z)) {
                    assertEquals(0, t);
                    assertEquals(Integer.MAX_VALUE, isle.bottom(x, z));
                    continue;
                }
                assertTrue(t >= SkyIsle.RIM && t <= isle.deepest(), "thickness " + t);
                deep = Math.max(deep, t);
            }
        }
        assertTrue(deep >= 24, "the middle hangs about its depth: " + deep);
        assertFalse(isle.on(isle.reachX() + 1, 0));
        assertFalse(isle.on(0, isle.reachZ() + 1));
        assertTrue(isle.on(isle.rim(1, 0), 0));
        assertFalse(isle.on(isle.rim(1, 0) + 1, 0));
    }

    @Test
    void theSpotKeepsClearOfTheWildIslands() {
        assertEquals(List.of(8, 8), list(SkySite.spot(8, 8, 64, 128, List.of())));
        // one island right on the middle: the spot moves as far off as it can reach, and that is not enough at 128
        assertTrue(SkySite.spot(0, 0, 64, 128, List.of(new int[] {0, 0})).isEmpty());
        Optional<int[]> off = SkySite.spot(0, 0, 64, 80, List.of(new int[] {0, 0}));
        assertTrue(off.isPresent());
        assertTrue(Math.hypot(off.get()[0], off.get()[1]) >= 80);
        // islands on a 256 grid: the gap between four of them is found
        List<int[]> grid = List.of(new int[] {-128, -128}, new int[] {128, -128}, new int[] {-128, 128}, new int[] {128, 128});
        assertEquals(List.of(0, 0), list(SkySite.spot(32, -16, 64, 160, grid)));
    }

    @Test
    void theIsleRisesOverAPeakOrGivesUp() {
        SkySite.Settings s = SkySite.Settings.DEFAULT;
        int deepest = SkyIsle.deepest(s.depth());
        int open = SkySite.floor(s, 5L, 0, 0, 80, deepest, (x, z) -> 272).orElseThrow();
        assertTrue(open >= s.minLevel() && open <= s.maxLevel());
        int peak = SkySite.floor(s, 5L, 0, 0, 80, deepest, (x, z) -> x > 30 ? 460 : 272).orElseThrow();
        assertTrue(peak >= 460 + 1 + deepest + s.clearance());
        assertTrue(SkySite.floor(s, 5L, 0, 0, 80, deepest, (x, z) -> 700).isEmpty());
    }

    @Test
    void aTownIsSetOutAsIslesApartJoinedInOneTree() {
        // a hall and five houses packed along a street, as a town plan lays them
        List<int[]> rects = List.of(new int[] {-10, 3, 10, 20}, new int[] {-26, 3, -14, 13}, new int[] {14, 3, 25, 14},
                new int[] {-8, -12, 4, -1}, new int[] {8, -11, 19, -1}, new int[] {-24, -12, -12, -1});
        SkyCluster.Plan plan = SkyCluster.plan(rects, 6, 26, 22, 420, 99L);
        assertEquals(rects.size(), plan.parts().size());
        assertEquals(rects.size() - 1, plan.bridges().size(), "one tree of bridges");
        SkyCluster.Part hall = plan.parts().get(0);
        assertEquals(0, hall.dx() + hall.dy() + hall.dz(), "the hall stays where the plan put it");
        assertEquals(420, hall.isle().floor());
        for (int i = 0; i < rects.size(); i++) {
            SkyCluster.Part p = plan.parts().get(i);
            int[] r = rects.get(i);
            assertTrue(Math.abs(p.dy()) <= SkyCluster.RISE);
            assertEquals(420 + p.dy(), p.isle().floor());
            for (int x = r[0]; x <= r[2]; x++) {   // its building's footprint is ground, on no other isle
                for (int z = r[1]; z <= r[3]; z++) {
                    assertTrue(p.isle().on(x + p.dx(), z + p.dz()));
                    for (int j = 0; j < rects.size(); j++) {
                        if (j != i) assertFalse(plan.parts().get(j).isle().on(x + p.dx(), z + p.dz()), i + " on " + j);
                    }
                }
            }
        }
        assertTrue(plan.dock() > 0, "the dock is on an outer isle");
        for (SkyBridge b : plan.bridges()) {
            assertTrue(b.length() >= 2 * SkyBridge.INSIDE);
            assertTrue(Math.abs(b.y1() - b.y0()) <= SkyCluster.STEP);
            var cells = b.cells();
            assertTrue(cells.values().stream().anyMatch(SkyBridge.Cell::rail));
            assertEquals(b.y0(), cells.get(SkyBridge.key(b.x0(), b.z0())).y(), "level with the first isle's top");
            assertEquals(b.y1(), cells.get(SkyBridge.key(b.x1(), b.z1())).y(), "and with the second's");
        }
    }

    @Test
    void everySkyTownIsOfThePeoplesWhoFly() {
        assertEquals(SkyPeoples.AERIEBORN, SkyPeoples.lead());
        assertTrue(SkyPeoples.weights(Settlements.Size.HUB).keySet().stream().allMatch(SkyPeoples.FLYERS::containsKey));
    }

    private static List<Integer> list(Optional<int[]> at) {
        return at.map(a -> List.of(a[0], a[1])).orElse(List.of());
    }
}
