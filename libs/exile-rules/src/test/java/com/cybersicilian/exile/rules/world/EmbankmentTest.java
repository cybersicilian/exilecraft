package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.WayOut.Land;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;

/** A seven-wide square footing at the origin, its floor at 70, on land of the given shape. */
class EmbankmentTest {
    private static final int HALF = 40;
    private static final int FLOOR = 70;
    private static final int FOOT = 3;

    @Test
    void levelGroundNeedsNoBank() {
        int[] bank = heap(land((x, z) -> FLOOR), 24);
        for (int top : bank) {
            assertEquals(Embankment.NONE, top);
        }
    }

    @Test
    void theBankFallsABlockABlockToTheGround() {
        Land land = land((x, z) -> FLOOR - 6);
        int[] bank = heap(land, 24);
        assertEquals(FLOOR, at(land, bank, FOOT + 1, 0), "the first ring is level with the floor");
        assertEquals(FLOOR - 1, at(land, bank, FOOT + 2, 0));
        assertEquals(FLOOR - 5, at(land, bank, FOOT + 6, 0), "a block over the ground");
        assertEquals(Embankment.NONE, at(land, bank, FOOT + 7, 0), "down to the ground: left as it is");
        assertEquals(Embankment.NONE, at(land, bank, 0, 0), "the footing is the building's");
        assertEquals(FLOOR - 1, at(land, bank, FOOT + 1, FOOT + 1), "the corner is rounded off, not squared");
    }

    @Test
    void theBankFollowsTheLand() {
        // The land climbs past the floor to the east and falls away to the west.
        Land land = land((x, z) -> FLOOR - 4 + x / 2);
        int[] bank = heap(land, 24);
        assertEquals(Embankment.NONE, at(land, bank, FOOT + 4, 0), "ground over the bank is left as it is");
        assertTrue(at(land, bank, -FOOT - 4, 0) > land.top(-FOOT - 4, 0), "the low side is banked");
        int west = -FOOT - 1;
        while (at(land, bank, west, 0) != Embankment.NONE) {
            west--;
        }
        assertTrue(west > -HALF, "it meets the falling land");
        assertWalkable(land, bank);
    }

    @Test
    void theBankStopsAtItsReach() {
        Land land = land((x, z) -> FLOOR - 50);
        int[] bank = heap(land, 10);
        assertEquals(FLOOR - 9, at(land, bank, FOOT + 10, 0));
        assertEquals(Embankment.NONE, at(land, bank, FOOT + 11, 0));
        assertWalkable(land, bank);
    }

    @Test
    void aFootingForOtherLandIsRefused() {
        Land land = land((x, z) -> FLOOR);
        assertThrows(IllegalArgumentException.class, () -> Embankment.heap(land, new int[3], 24));
    }

    private static int[] heap(Land land, int reach) {
        int[] footing = new int[land.top().length];
        for (int z = -HALF; z < HALF; z++) {
            for (int x = -HALF; x < HALF; x++) {
                boolean founded = Math.abs(x) <= FOOT && Math.abs(z) <= FOOT;
                footing[land.index(x, z)] = founded ? FLOOR : Embankment.NONE;
            }
        }
        return Embankment.heap(land, footing, reach);
    }

    private static int at(Land land, int[] bank, int x, int z) {
        return bank[land.index(x, z)];
    }

    /** Every column of the bank is a block's step at most from its banked neighbours. */
    private static void assertWalkable(Land land, int[] bank) {
        for (int z = -HALF; z < HALF - 1; z++) {
            for (int x = -HALF; x < HALF - 1; x++) {
                int here = at(land, bank, x, z);
                for (int there : new int[] {at(land, bank, x + 1, z), at(land, bank, x, z + 1)}) {
                    if (here != Embankment.NONE && there != Embankment.NONE) {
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
