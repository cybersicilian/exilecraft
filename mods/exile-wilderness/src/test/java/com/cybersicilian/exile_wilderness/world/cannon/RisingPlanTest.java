package com.cybersicilian.exile_wilderness.world.cannon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The Cannon's lower sections stand where docs/stellar-cannon.md says, and the bore has a wall all round. */
class RisingPlanTest {
    /** The overworld's pole: the land's circle (9,763) and the Boundary Seas' 256. */
    private static final double POLE = 10019;

    @Test
    void theMouthsStandSixteenInsideEachRimDueSouth() {
        assertEquals(610, RisingPlan.mouthZ(POLE, RisingPlan.SECTIONS.get(0)));
        assertEquals(1236, RisingPlan.mouthZ(POLE, RisingPlan.SECTIONS.get(1)));
        assertEquals(2488, RisingPlan.mouthZ(POLE, RisingPlan.SECTIONS.get(2)));
    }

    @Test
    void theBreechIsAtTheBottomAndTheHiveIsPassedBy() {
        assertEquals(0, RisingPlan.indexOf("exile_wilderness:core"));
        assertEquals(2, RisingPlan.indexOf("undergarden:undergarden"));
        assertEquals(-1, RisingPlan.indexOf("minetorio:biter_dimension"));
        assertEquals(-1, RisingPlan.indexOf("minecraft:overworld"));
    }

    @Test
    void theBoreIsWalledAllRound() {
        int reach = RisingPlan.BORE + RisingPlan.WALL + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (!RisingPlan.inBore(dx, dz)) continue;
                for (int[] n : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = dx + n[0], z = dz + n[1];
                    assertTrue(RisingPlan.inBore(x, z) || RisingPlan.inWall(x, z), "a gap in the wall at " + x + ", " + z);
                }
            }
        }
        assertTrue(RisingPlan.inBore(0, RisingPlan.BORE));
        assertTrue(RisingPlan.inWall(0, RisingPlan.BORE + 1));
    }

    @Test
    void theHatchOpensFromBelowFirst() {
        assertFalse(RisingPlan.hatchOpensFromAbove(false));
        assertTrue(RisingPlan.hatchOpensFromAbove(true));
    }
}
