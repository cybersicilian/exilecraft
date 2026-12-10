package com.cybersicilian.exile.rules.ziggurat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ZigguratPlanTest {
    private static final int TOP = ZigguratPlan.FLOORS;

    @Test
    void eachFloorIsSmallerAndInsideItsTerrace() {
        for (int f = 1; f <= TOP; f++) {
            assertTrue(ZigguratPlan.interiorHalf(f) >= 4, "floor " + f + " too small");
            assertTrue(ZigguratPlan.outerHalf(f) - ZigguratPlan.interiorHalf(f) >= 3, "floor " + f + " wall too thin");
            if (f > 1) {
                assertEquals(ZigguratPlan.interiorHalf(f - 1) - 1, ZigguratPlan.interiorHalf(f));
                assertTrue(ZigguratPlan.outerHalf(f) <= ZigguratPlan.outerHalf(f - 1));
            }
        }
        assertEquals(61, 2 * ZigguratPlan.interiorHalf(1) + 1);
        assertEquals(9, 2 * ZigguratPlan.interiorHalf(TOP) + 1);
        assertTrue(ZigguratPlan.plinthHalf() > ZigguratPlan.outerHalf(1));
    }

    @Test
    void heightsMapBackToTheirFloor() {
        for (int f = 1; f <= TOP; f++) {
            int y = ZigguratPlan.floorY(f);
            assertEquals(0, ZigguratPlan.floorAt(y), "a slab is no room's");
            for (int dy = 1; dy < ZigguratPlan.FLOOR_HEIGHT; dy++) assertEquals(f, ZigguratPlan.floorAt(y + dy));
        }
        assertEquals(0, ZigguratPlan.floorAt(ZigguratPlan.roofY()));
        assertEquals(0, ZigguratPlan.floorAt(-3));
    }

    @Test
    void everyStairClimbsInsideBothRoomsAndLandsOnTheNextFloor() {
        for (int f = 1; f < TOP; f++) {
            List<ZigguratPlan.Step> steps = ZigguratPlan.stair(f);
            assertEquals(2 * ZigguratPlan.FLOOR_HEIGHT, steps.size());
            for (ZigguratPlan.Step s : steps) {
                assertTrue(ZigguratPlan.inRoom(f, s.dx(), s.dz()), "floor " + f + " step outside its room");
                assertTrue(ZigguratPlan.inRoom(f + 1, s.dx(), s.dz()), "floor " + f + " step outside the room above");
                assertFalse(Math.abs(s.dx()) <= 1 && Math.abs(s.dz()) <= 1, "floor " + f + " stair on the Egress");
            }
            // The landing (one past the sixth step) is inside the room above.
            ZigguratPlan.Step last = steps.get(steps.size() - 1);
            int sz = ZigguratPlan.cornerZ(ZigguratPlan.stairCorner(f));
            assertTrue(ZigguratPlan.inRoom(f + 1, last.dx(), last.dz() + sz));
            assertEquals(4, ZigguratPlan.stairOpening(f).size());
        }
        assertTrue(ZigguratPlan.stair(TOP).isEmpty());
    }

    @Test
    void consecutiveStairsStandInDifferentCorners() {
        Set<Integer> seen = new HashSet<>();
        for (int f = 1; f < TOP; f++) {
            assertNotEquals(ZigguratPlan.stairCorner(f), ZigguratPlan.stairCorner(f + 1));
            seen.add(ZigguratPlan.stairCorner(f));
        }
        assertEquals(4, seen.size());
    }

    @Test
    void floorsGetHarderAndRicherAsTheyRise() {
        for (int f = 2; f <= TOP; f++) {
            assertTrue(ZigguratPlan.healthFactor(f) > ZigguratPlan.healthFactor(f - 1));
            assertTrue(ZigguratPlan.damageFactor(f) > ZigguratPlan.damageFactor(f - 1));
            assertTrue(ZigguratPlan.monsterLevel(f) >= ZigguratPlan.monsterLevel(f - 1));
            assertTrue(ZigguratPlan.hazards(f) >= ZigguratPlan.hazards(f - 1));
            assertTrue(ZigguratPlan.wards(f) >= ZigguratPlan.wards(f - 1));
            assertTrue(ZigguratPlan.lootBand(f) >= ZigguratPlan.lootBand(f - 1));
            assertTrue(ZigguratPlan.hazardsAt(f).size() >= ZigguratPlan.hazardsAt(f - 1).size());
        }
        assertEquals(ZigguratPlan.FOOT_LEVEL, ZigguratPlan.monsterLevel(1));
        assertEquals(999, ZigguratPlan.monsterLevel(TOP));
        assertEquals(9, ZigguratPlan.lootBand(TOP));
        assertTrue(ZigguratPlan.wardHits(TOP) <= 7, "a ward's strikes fit its block state");
        assertEquals(List.of(9, 18, 27), java.util.stream.IntStream.rangeClosed(1, TOP)
                .filter(ZigguratPlan::championFloor).boxed().toList());
    }

    @Test
    void monstersGrowWithFloorAndPartyButFitTheRoom() {
        assertTrue(ZigguratPlan.monsters(10, 1) > ZigguratPlan.monsters(1, 1));
        assertTrue(ZigguratPlan.monsters(5, 4) > ZigguratPlan.monsters(5, 1));
        int side = 2 * ZigguratPlan.interiorHalf(TOP) + 1;
        assertTrue(ZigguratPlan.monsters(TOP, 8) <= side * side / 6);
        assertTrue(ZigguratPlan.monsters(TOP, 1) >= 4);
    }

    @Test
    void lightsDimInTheUpperFloors() {
        assertEquals(1.0, ZigguratPlan.lightShare(12));
        assertTrue(ZigguratPlan.lightShare(18) < 1.0);
        assertEquals(0.0, ZigguratPlan.lightShare(TOP));
    }

    @Test
    void floorsOutsideTheZigguratAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ZigguratPlan.interiorHalf(0));
        assertThrows(IllegalArgumentException.class, () -> ZigguratPlan.healthFactor(TOP + 1));
    }
}
