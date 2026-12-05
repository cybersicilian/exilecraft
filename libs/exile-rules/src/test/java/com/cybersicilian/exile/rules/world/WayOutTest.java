package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.WayOut.Exit;
import com.cybersicilian.exile.rules.world.WayOut.Land;
import com.cybersicilian.exile.rules.world.WayOut.Way;
import java.util.List;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;

/** A door on a 9 by 3 apron at the origin, its exits the Wake Hall's: ahead (south), east and west. */
class WayOutTest {
    private static final int HALF = 60;
    private static final int DOOR = 64;
    private static final List<Exit> EXITS =
            List.of(new Exit(0, 1, 0, 1, 0), new Exit(4, 0, 1, 0, 12), new Exit(-4, 0, -1, 0, 12));

    @Test
    void aDoorOnLevelGroundNeedsNoStair() {
        assertTrue(leadsOut(land((x, z) -> DOOR)));
        assertTrue(leadsOut(land((x, z) -> DOOR + z / 2)), "a slope you can walk");
    }

    @Test
    void aPitIsClimbedByAFlight() {
        Land pit = land((x, z) -> Math.max(Math.abs(x), Math.abs(z)) < 20 ? DOOR : DOOR + 10);
        assertFalse(leadsOut(pit));
        Way way = way(pit);
        assertFalse(way.tower(), "ten blocks is a flight, not a tower");
        assertEquals(0, way.exit().dx(), "ahead of the door, where it is seen");
        assertEquals(DOOR + 10, way.end());
        assertWalkable(pit, way);
    }

    @Test
    void aSpireIsLeftByAFlightDown() {
        Land spire = land((x, z) -> Math.max(Math.abs(x), Math.abs(z)) < 8 ? DOOR : DOOR - 12);
        assertFalse(leadsOut(spire));
        Way way = way(spire);
        assertFalse(way.tower());
        assertEquals(DOOR - 12, way.end());
        assertWalkable(spire, way);
    }

    @Test
    void theNearestWayOutWins() {
        Land notch = land((x, z) -> x < -4 && Math.abs(z) < 30 ? DOOR + 2 : apron(x, z) ? DOOR : DOOR + 30);
        Way way = way(notch);
        assertEquals(-1, way.exit().dx());
        assertTrue(way.floors().length <= 3, "a step or two, not " + way.floors().length);
    }

    @Test
    void aHallFarAboveTheLandGetsATowerClearOfWhatIsBarred() {
        Land flat = land((x, z) -> apron(x, z) ? DOOR : -61);
        Way way = WayOut.plan(flat, WayOut.openGround(flat), EXITS, (x, y, z) -> y < 0 && Math.abs(x) <= 40 && Math.abs(z) <= 40)
                .orElseThrow();
        assertTrue(way.tower());
        assertEquals(-61, way.end());
        int wall = Math.abs(way.exit().x() + way.exit().z()) + way.floors().length + 1;
        assertTrue(wall > 40, "the tower stands past what is barred, not at " + wall);
        assertWalkable(flat, way);
    }

    @Test
    void cliffsTooSteepForAFlightGetATower() {
        Land crater = land((x, z) -> {
            int out = Math.max(Math.abs(x), Math.abs(z));
            return out < 12 ? DOOR : DOOR + 70;
        });
        Way way = way(crater);
        assertTrue(way.tower());
        assertEquals(DOOR + 70, way.end());
        assertWalkable(crater, way);
    }

    @Test
    void noLandMeansNoStair() {
        boolean[] wet = new boolean[(2 * HALF + 1) * (2 * HALF + 1)];
        java.util.Arrays.fill(wet, true);
        Land sea = new Land(-HALF, -HALF, 2 * HALF + 1, 2 * HALF + 1, land((x, z) -> apron(x, z) ? DOOR : DOOR - 9).top(), wet);
        assertTrue(WayOut.plan(sea, WayOut.openGround(sea), EXITS, (x, y, z) -> false).isEmpty());
    }

    @Test
    void aTowersStairNeverRunsTooLowOverItself() {
        for (int rise = 1; rise < 200; rise++) {
            if (!WayOut.towerFits(rise)) {
                continue;
            }
            int walk = WayOut.towerWalk(rise);
            assertEquals(WayOut.HALF_TURN, walk % WayOut.TURN, "it comes out across from where it went in");
            assertTrue(walk > rise, "it stands level at the way out");
            for (int j = WayOut.TURN; j <= walk; j++) {
                int over = Math.min(j, rise) - Math.min(j - WayOut.TURN, rise);
                assertTrue(over == 0 || over >= 4, "rise " + rise + ": step " + j + " is " + over + " over the turn below");
            }
        }
    }

    private static boolean apron(int x, int z) {
        return Math.abs(x) <= 4 && Math.abs(z) <= 1;
    }

    private static Land land(IntBinaryOperator height) {
        int side = 2 * HALF + 1;
        int[] top = new int[side * side];
        for (int z = -HALF; z <= HALF; z++) {
            for (int x = -HALF; x <= HALF; x++) {
                top[(z + HALF) * side + x + HALF] = height.applyAsInt(x, z);
            }
        }
        return new Land(-HALF, -HALF, side, side, top, new boolean[top.length]);
    }

    private static boolean leadsOut(Land land) {
        return WayOut.openGround(land)[land.index(0, 0)];
    }

    private static Way way(Land land) {
        return WayOut.plan(land, WayOut.openGround(land), EXITS, (x, y, z) -> false).orElseThrow();
    }

    private static void assertWalkable(Land land, Way way) {
        for (int k = 1; k <= way.floors().length; k++) {
            assertTrue(Math.abs(way.floor(land, k) - way.floor(land, k - 1)) <= 1, "a step of more than a block at " + k);
        }
        int last = way.floor(land, way.floors().length);
        if (way.tower()) {
            assertTrue(WayOut.towerFits(Math.abs(way.end() - last)));
        } else {
            assertEquals(way.end(), last);
        }
    }
}
