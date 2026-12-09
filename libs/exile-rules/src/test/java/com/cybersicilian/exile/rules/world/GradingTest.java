package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.WayOut.Land;
import java.util.Arrays;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;

/** A seven-wide square footing at the origin, its floor at 70, on land of the given shape. */
class GradingTest {
    private static final int HALF = 40;
    private static final int FLOOR = 70;
    private static final int FOOT = 3;

    @Test
    void levelGroundIsLeftAsItIs() {
        for (int top : grade(land((x, z) -> FLOOR), 24)) {
            assertEquals(Grading.NONE, top);
        }
        for (int top : grade(land((x, z) -> FLOOR + 1), 24)) {
            assertEquals(Grading.NONE, top, "a block's step up from the floor needs no cutting");
        }
    }

    @Test
    void theBankFallsABlockABlockToTheGround() {
        Land land = land((x, z) -> FLOOR - 6);
        int[] grade = grade(land, 24);
        assertEquals(FLOOR, at(land, grade, FOOT + 1, 0), "the first ring is level with the floor");
        assertEquals(FLOOR - 1, at(land, grade, FOOT + 2, 0));
        assertEquals(FLOOR - 5, at(land, grade, FOOT + 6, 0), "a block over the ground");
        assertEquals(Grading.NONE, at(land, grade, FOOT + 7, 0), "down to the ground: left as it is");
        assertEquals(Grading.NONE, at(land, grade, 0, 0), "the footing is the building's");
        assertEquals(FLOOR - 1, at(land, grade, FOOT + 1, FOOT + 1), "the corner is rounded off, not squared");
        assertWalkable(land, grade);
    }

    @Test
    void theCuttingRisesABlockABlockToTheGround() {
        Land land = land((x, z) -> FLOOR + 6);
        int[] grade = grade(land, 24);
        assertEquals(FLOOR + 1, at(land, grade, FOOT + 1, 0), "the first ring is a block over the floor");
        assertEquals(FLOOR + 5, at(land, grade, FOOT + 5, 0), "a block under the ground");
        assertEquals(Grading.NONE, at(land, grade, FOOT + 6, 0), "up to the ground: left as it is");
        assertEquals(FLOOR + 2, at(land, grade, FOOT + 1, FOOT + 1), "the corner is rounded off, not squared");
        assertWalkable(land, grade);
    }

    @Test
    void theGradingFollowsTheLand() {
        // A hillside: the land falls away to the west, and to the east it climbs steeply and levels off ten over.
        Land land = land((x, z) -> x < 0 ? FLOOR - 4 + x / 2 : FLOOR + Math.min(10, 2 * Math.max(0, x - FOOT)));
        int[] grade = grade(land, 24);
        assertTrue(at(land, grade, -FOOT - 4, 0) > land.top(-FOOT - 4, 0), "the low side is banked");
        assertTrue(at(land, grade, FOOT + 4, 0) < land.top(FOOT + 4, 0), "the high side is cut back");
        assertEquals(FLOOR + 9, at(land, grade, FOOT + 9, 0));
        assertEquals(Grading.NONE, at(land, grade, FOOT + 10, 0), "the cutting meets the level ground ten over");
        int west = -FOOT - 1;
        while (at(land, grade, west, 0) != Grading.NONE) {
            west--;
        }
        assertTrue(west > -HALF, "the bank meets the falling land");
        assertWalkable(land, grade);
    }

    @Test
    void waterIsNeverCut() {
        int size = 2 * HALF;
        int[] top = new int[size * size];
        boolean[] wet = new boolean[top.length];
        Arrays.fill(top, FLOOR + 6);
        Arrays.fill(wet, true);
        int[] grade = grade(new Land(-HALF, -HALF, size, size, top, wet), 24);
        for (int g : grade) {
            assertEquals(Grading.NONE, g);
        }
    }

    @Test
    void theGradingStopsAtItsReach() {
        Land low = land((x, z) -> FLOOR - 50);
        int[] bank = grade(low, 10);
        assertEquals(FLOOR - 9, at(low, bank, FOOT + 10, 0));
        assertEquals(Grading.NONE, at(low, bank, FOOT + 11, 0));
        Land high = land((x, z) -> FLOOR + 50);
        int[] cut = grade(high, 10);
        assertEquals(FLOOR + 10, at(high, cut, FOOT + 10, 0));
        assertEquals(Grading.NONE, at(high, cut, FOOT + 11, 0));
        assertWalkable(low, bank);
        assertWalkable(high, cut);
    }

    @Test
    void aFootingForOtherLandIsRefused() {
        Land land = land((x, z) -> FLOOR);
        assertThrows(IllegalArgumentException.class, () -> Grading.grade(land, new int[3], 24));
    }

    private static int[] grade(Land land, int reach) {
        int[] footing = new int[land.top().length];
        for (int z = -HALF; z < HALF; z++) {
            for (int x = -HALF; x < HALF; x++) {
                boolean founded = Math.abs(x) <= FOOT && Math.abs(z) <= FOOT;
                footing[land.index(x, z)] = founded ? FLOOR : Grading.NONE;
            }
        }
        return Grading.grade(land, footing, reach);
    }

    private static int at(Land land, int[] grade, int x, int z) {
        return grade[land.index(x, z)];
    }

    /** Every graded column is a block's step at most from its graded neighbours. */
    private static void assertWalkable(Land land, int[] grade) {
        for (int z = -HALF; z < HALF - 1; z++) {
            for (int x = -HALF; x < HALF - 1; x++) {
                int here = at(land, grade, x, z);
                for (int there : new int[] {at(land, grade, x + 1, z), at(land, grade, x, z + 1)}) {
                    if (here != Grading.NONE && there != Grading.NONE) {
                        assertTrue(Math.abs(here - there) <= 1, "a step of " + (here - there) + " at " + x + ", " + z);
                    }
                }
            }
        }
    }

    private static Land land(IntBinaryOperator height) {
        int size = 2 * HALF;
        int[] top = new int[size * size];
        Land land = new Land(-HALF, -HALF, size, size, top, new boolean[top.length]);
        for (int z = -HALF; z < HALF; z++) {
            for (int x = -HALF; x < HALF; x++) {
                top[land.index(x, z)] = height.applyAsInt(x, z);
            }
        }
        return land;
    }
}
