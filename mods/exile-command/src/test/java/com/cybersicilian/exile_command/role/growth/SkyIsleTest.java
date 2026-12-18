package com.cybersicilian.exile_command.role.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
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
        int min = 380, max = 520, clearance = 16, deepest = SkyIsle.deepest(18);
        int open = SkySite.floor(min, max, clearance, 5L, 0, 0, 80, deepest, (x, z) -> 272).orElseThrow();
        assertTrue(open >= min && open <= max);
        int peak = SkySite.floor(min, max, clearance, 5L, 0, 0, 80, deepest, (x, z) -> x > 30 ? 460 : 272).orElseThrow();
        assertTrue(peak >= 460 + 1 + deepest + clearance);
        assertTrue(SkySite.floor(min, max, clearance, 5L, 0, 0, 80, deepest, (x, z) -> 700).isEmpty());
    }

    @Test
    void aTownIsSetOutAsIslesApartJoinedIntoOneInEveryForm() {
        // a hall and ten houses packed along two streets, as a town plan lays them
        List<int[]> rects = List.of(new int[] {-10, 3, 10, 20}, new int[] {-26, 3, -14, 13}, new int[] {14, 3, 25, 14},
                new int[] {-8, -12, 4, -1}, new int[] {8, -11, 19, -1}, new int[] {-24, -12, -12, -1}, new int[] {-40, 3, -30, 12},
                new int[] {29, 3, 40, 13}, new int[] {23, -12, 34, -1}, new int[] {-38, -13, -28, -1}, new int[] {-6, -28, 6, -16});
        java.util.Set<Integer> counts = new java.util.HashSet<>();
        int sagging = 0, winding = 0, loops = 0, trees = 0, far = 0, isles = 0, webbed = 0;
        for (SkyCluster.Form form : SkyCluster.Form.values()) {
            for (long seed = 1; seed <= 8; seed++) {
                SkyCluster.Plan plan = SkyCluster.plan(rects, 6, 26, 26, 420, seed, 3, form);
                String what = form + " seed " + seed;
                counts.add(plan.isles().size());
                int gardens = plan.isles().size() - plan.built();
                assertTrue(gardens >= 1 && gardens <= 4, what + ": a roost isle and up to three wild ones");
                assertEquals(plan.built(), plan.roost(), what + ": one roost isle");
                int[] degree = new int[plan.isles().size()];
                for (SkyBridge b : plan.bridges()) {
                    degree[isleAt(plan, b.x0(), b.z0())]++;
                    degree[isleAt(plan, b.x1(), b.z1())]++;
                }
                for (int d : degree) {
                    isles++;
                    if (d >= 2) webbed++;
                    assertTrue(d <= SkyCluster.WEB + 2, what + ": " + d + " bridges on one isle");
                }
                if (plan.bridges().size() == plan.isles().size() - 1) trees++;
                else loops++;
                for (SkyIsle isle : plan.isles()) if (Math.abs(isle.floor() - 420) >= 4) far++;
                assertEquals(rects.size(), plan.parts().size(), what);
                assertTrue(plan.reach() <= SkyCluster.SPREAD, what + " reaches " + plan.reach());
                SkyCluster.Part hall = plan.parts().get(0);
                assertEquals(0, hall.isle(), what);
                assertEquals(0, Math.abs(hall.dx()) + Math.abs(hall.dy()) + Math.abs(hall.dz()), what + ": the hall stays put");
                assertEquals(420, plan.isles().get(0).floor(), what);
                for (int i = 0; i < rects.size(); i++) {
                    SkyCluster.Part p = plan.parts().get(i);
                    int[] r = rects.get(i);
                    assertEquals(420 + p.dy(), plan.isles().get(p.isle()).floor(), what);
                    assertTrue(p.dy() >= -SkyCluster.DROP && p.dy() <= SkyCluster.STAIR_TOP, what);
                    for (int x = r[0]; x <= r[2]; x++) {   // its footprint is ground on its isle, and on no other
                        for (int z = r[1]; z <= r[3]; z++) {
                            for (int k = 0; k < plan.isles().size(); k++) {
                                assertEquals(k == p.isle(), plan.isles().get(k).on(x + p.dx(), z + p.dz()), what + ": building " + i + " on isle " + k);
                            }
                        }
                    }
                }
                assertTrue(plan.dock() < plan.isles().size(), what);
                // one town: every isle is reached from the hall's by the bridges, none climbing more than a step a block
                boolean[] seen = new boolean[plan.isles().size()];
                seen[0] = true;
                for (int round = 0; round < seen.length; round++) {
                    for (SkyBridge b : plan.bridges()) {
                        int from = isleAt(plan, b.x0(), b.z0()), to = isleAt(plan, b.x1(), b.z1());
                        assertTrue(from >= 0 && to >= 0 && from != to, what + ": a bridge ends on two isles");
                        if (seen[from] || seen[to]) seen[from] = seen[to] = true;
                    }
                }
                for (boolean s : seen) assertTrue(s, what + ": an isle no bridge reaches");
                for (SkyBridge b : plan.bridges()) {
                    assertTrue(Math.abs(b.y1() - b.y0()) <= SkyCluster.STEP, what);
                    assertTrue(b.sag() >= 0 && b.sag() <= SkyBridge.SAG && Math.abs(b.bow()) <= SkyCluster.BOW && Math.abs(b.wind()) <= SkyCluster.WIND, what);
                    // walkable: the steepest of the deck is no more than half a block a block
                    assertTrue(Math.abs(b.y1() - b.y0()) + 4 * b.sag() <= SkyBridge.STEEP * b.span() + 0.01, what + ": too steep");
                    if (b.sag() > 0) {
                        sagging++;
                        assertTrue(b.at(b.length() / 2)[2] < (b.y0() + b.y1()) / 2.0 + 1, what + ": it hangs under the straight line");
                    }
                    if (b.bow() != 0 || b.wind() != 0) winding++;
                    for (long key : b.cells().keySet()) {   // over no third isle
                        int over = isleAt(plan, SkyBridge.x(key), SkyBridge.z(key));
                        assertTrue(over < 0 || over == isleAt(plan, b.x0(), b.z0()) || over == isleAt(plan, b.x1(), b.z1()), what + ": over isle " + over);
                    }
                    assertTrue(b.length() >= 2 * SkyBridge.INSIDE, what);
                    var cells = b.cells();
                    assertEquals(b.y0(), cells.get(SkyBridge.key(b.x0(), b.z0())).y(), what + ": level with the first isle's top");
                    assertEquals(b.y1(), cells.get(SkyBridge.key(b.x1(), b.z1())).y(), what + ": and with the second's");
                }
            }
        }
        assertTrue(counts.size() >= 4, "towns differ in how many isles they have: " + counts);
        assertTrue(sagging >= 60 && winding >= 60, sagging + " bridges sag, " + winding + " wind");
        assertTrue(loops >= 24 && webbed * 2 >= isles, "a web: " + loops + " of 32 towns with a loop, " + webbed + " of " + isles + " isles with two bridges or more");
        assertTrue(far >= 60, "isles stand at unlike heights: " + far + " four or more off the hall's");
        assertEquals(SkyCluster.Form.CLUSTER, SkyCluster.plan(rects.subList(0, 2), 6, 26, 26, 420, 3L, 0, SkyCluster.Form.RING).form(),
                "too few isles for a form");
    }

    @Test
    void flyersWorksStandInOpenSkyWithNoWayUpButWings() {
        List<int[]> rects = List.of(new int[] {-10, 3, 10, 20}, new int[] {-26, 3, -14, 13}, new int[] {14, 3, 25, 14},
                new int[] {-8, -12, 4, -1}, new int[] {8, -11, 19, -1}, new int[] {-24, -12, -12, -1});
        int ledges = 0;
        for (SkyCluster.Form form : SkyCluster.Form.values()) {
            SkyCluster.Plan plan = SkyCluster.plan(rects, 6, 26, 26, 420, 5L, 2, form);
            assertEquals(plan.isles().size(), plan.ledges().size());
            assertTrue(plan.roost() == plan.built() && plan.garden(plan.roost()), "the roost is the first garden isle");
            for (int i = 0; i < plan.isles().size(); i++) {
                SkyIsle isle = plan.isles().get(i);
                int side = plan.ledges().get(i);
                if (plan.garden(i) || i == plan.dock()) assertEquals(-1, side, "no ledge on a garden isle or the dock's");
                if (side >= 0) {
                    ledges++;
                    List<SkyWorks.Cell> ledge = SkyWorks.ledge(isle, side);
                    assertTrue(ledge.stream().anyMatch(c -> c.kind() == SkyWorks.Kind.LANTERN));
                    for (SkyWorks.Cell c : ledge) {   // over open sky: on no isle, its own included
                        for (SkyIsle o : plan.isles()) assertFalse(o.on(c.x(), c.z()), form + ": a ledge over an isle");
                        if (c.kind() == SkyWorks.Kind.PLANKS) assertEquals(isle.floor() - 1, c.y());
                    }
                }
                if (plan.roost() == i) {
                    List<SkyWorks.Cell> spire = SkyWorks.roost(isle);
                    assertEquals(5, SkyWorks.masts(isle).size());
                    for (int[] m : SkyWorks.masts(isle)) assertEquals(0, plan.reliefs().get(i).rise(isle, m[0], m[1]), "a mast on level ground");
                    assertTrue(spire.stream().filter(c -> c.kind() == SkyWorks.Kind.LANTERN).count() == 5, "a lantern a mast");
                    int tall = SkyWorks.spire(isle);
                    assertTrue(tall >= SkyWorks.SPIRE && tall + 2 <= SkyWorks.TOP);
                    assertTrue(spire.stream().allMatch(c -> c.y() >= isle.floor() && c.y() <= isle.floor() + SkyWorks.TOP));
                    assertTrue(spire.stream().allMatch(c -> isle.on(c.x(), c.z())), "the spire stands on its isle");
                    assertTrue(spire.stream().filter(c -> c.kind() == SkyWorks.Kind.PLANKS && c.y() < isle.floor() + tall).count() >= SkyWorks.ARM,
                            "a perch arm at least");
                }
            }
        }
        assertTrue(ledges >= 4, "ledges are common: " + ledges);
    }

    @Test
    void theIslesTopsRollButStayLevelWhereSomethingStands() {
        List<int[]> rects = List.of(new int[] {-10, 3, 10, 20}, new int[] {-26, 3, -14, 13}, new int[] {14, 3, 25, 14},
                new int[] {-8, -12, 4, -1}, new int[] {8, -11, 19, -1}, new int[] {-24, -12, -12, -1});
        int rolling = 0, wet = 0, highest = 0;
        for (long seed = 1; seed <= 6; seed++) {
            SkyCluster.Plan plan = SkyCluster.plan(rects, 6, 26, 26, 420, seed, 3);
            assertEquals(plan.isles().size(), plan.reliefs().size());
            for (int r = 0; r < rects.size(); r++) {   // level under every building, and a block round it
                SkyCluster.Part p = plan.parts().get(r);
                int[] f = rects.get(r);
                for (int x = f[0] - 1; x <= f[2] + 1; x++) {
                    for (int z = f[1] - 1; z <= f[3] + 1; z++) {
                        assertEquals(0, plan.reliefs().get(p.isle()).rise(plan.isles().get(p.isle()), x + p.dx(), z + p.dz()));
                    }
                }
            }
            for (SkyBridge b : plan.bridges()) {   // and where a bridge lands
                assertEquals(0, plan.reliefs().get(isleAt(plan, b.x0(), b.z0())).rise(plan.isles().get(isleAt(plan, b.x0(), b.z0())), b.x0(), b.z0()));
                assertEquals(0, plan.reliefs().get(isleAt(plan, b.x1(), b.z1())).rise(plan.isles().get(isleAt(plan, b.x1(), b.z1())), b.x1(), b.z1()));
            }
            for (int i = 0; i < plan.isles().size(); i++) {
                SkyIsle isle = plan.isles().get(i);
                SkyRelief relief = plan.reliefs().get(i);
                if (i == 0) assertEquals(0, relief.dip(), "no hollow on the hall's isle");
                if (relief.wet()) wet++;
                boolean rolls = false;
                for (int x = isle.cx() - isle.reachX() - 2; x <= isle.cx() + isle.reachX() + 2; x++) {
                    for (int z = isle.cz() - isle.reachZ() - 2; z <= isle.cz() + isle.reachZ() + 2; z++) {
                        int rise = relief.rise(isle, x, z);
                        assertTrue(rise >= -relief.dip() && rise <= relief.amp());
                        if (!isle.on(x, z)) assertEquals(0, rise);
                        else if (!isle.on(x + 1, z) || !isle.on(x - 1, z) || !isle.on(x, z + 1) || !isle.on(x, z - 1)) {
                            assertTrue(Math.abs(rise) <= 1, "the rim is all but level: " + rise);
                        }
                        if (relief.tarn(rise)) assertTrue(rise < 0 && relief.wet());
                        rolls |= rise != 0;
                        highest = Math.max(highest, rise);
                    }
                }
                if (rolls) rolling++;
            }
        }
        assertTrue(rolling >= 20, "most isles roll: " + rolling);
        assertTrue(wet >= 3, "some isles hold water: " + wet);
        assertTrue(highest >= SkyRelief.CRAG, "some knoll is high enough for bare rock: " + highest);
        assertEquals(0, SkyRelief.LEVEL.rise(new SkyIsle(0, 0, 20, 20, 400, 10, 1L), 3, 3));
    }

    @Test
    void aLandModelShapesTheTopsAndTheLevelGroundHolds() {
        List<int[]> rects = List.of(new int[] {-10, 3, 10, 20}, new int[] {-26, 3, -14, 13}, new int[] {14, 3, 25, 14});
        // a stand-in for Wayworks' land: a ridge every 24 blocks with a trench between, 5 to 35 high
        java.util.function.IntBinaryOperator land = (x, z) -> 20 + (int) Math.round(15 * Math.sin(x / 12.0) * Math.cos(z / 17.0));
        SkyCluster.Plan own = SkyCluster.plan(rects, 3, 26, 26, 420, 5L, 3);
        assertSame(own, own.shaped(null), "no land, no change");
        SkyCluster.Plan plan = own.shaped(land);
        int differs = 0, high = 0, low = 0;
        for (int i = 0; i < plan.isles().size(); i++) {
            SkyIsle isle = plan.isles().get(i);
            SkyRelief relief = plan.reliefs().get(i);
            assertNotNull(relief.land());
            assertEquals(own.reliefs().get(i).amp(), relief.amp());
            for (int x = isle.cx() - isle.reachX(); x <= isle.cx() + isle.reachX(); x++) {
                for (int z = isle.cz() - isle.reachZ(); z <= isle.cz() + isle.reachZ(); z++) {
                    int rise = relief.rise(isle, x, z);
                    assertTrue(rise >= -relief.dip() && rise <= relief.amp());
                    if (!isle.on(x, z)) assertEquals(0, rise);
                    if (rise != own.reliefs().get(i).rise(isle, x, z)) differs++;
                    if (rise >= 3) high++;
                    if (rise < 0) low++;
                }
            }
        }
        assertTrue(differs > 200 && high > 50 && low > 20, differs + " differ, " + high + " high, " + low + " low");
        for (int r = 0; r < rects.size(); r++) {
            SkyCluster.Part p = plan.parts().get(r);
            int[] f = rects.get(r);
            for (int x = f[0]; x <= f[2]; x++) {
                for (int z = f[1]; z <= f[3]; z++) {
                    assertEquals(0, plan.reliefs().get(p.isle()).rise(plan.isles().get(p.isle()), x + p.dx(), z + p.dz()));
                }
            }
        }
        assertEquals(plan.reliefs().get(1).base(), plan.raised(7).reliefs().get(1).base(), "raising keeps the land");
    }

    private static int isleAt(SkyCluster.Plan plan, int x, int z) {
        for (int i = 0; i < plan.isles().size(); i++) if (plan.isles().get(i).on(x, z)) return i;
        return -1;
    }

    @Test
    void aTownDrawsItsStyleFromItsSeed() {
        List<String> styles = List.of("japanese", "byzantines", "seljuk");
        java.util.Set<String> first = new java.util.HashSet<>();
        for (long seed = 0; seed < 64; seed++) {
            List<String> mine = SkySite.styles(styles, seed * 7919);
            assertEquals(3, new java.util.HashSet<>(mine).size());
            first.add(mine.get(0));
        }
        assertEquals(3, first.size(), "every style leads somewhere");
    }

    @Test
    void everySkyTownIsOfThePeoplesWhoFly() {
        assertEquals(SkyPeoples.AERIEBORN, SkyPeoples.lead());
        assertTrue(SkyPeoples.weights().keySet().stream().allMatch(SkyPeoples.FLYERS::containsKey));
    }

    private static List<Integer> list(Optional<int[]> at) {
        return at.map(a -> List.of(a[0], a[1])).orElse(List.of());
    }
}
