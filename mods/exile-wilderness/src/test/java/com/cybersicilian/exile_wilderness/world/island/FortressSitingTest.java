package com.cybersicilian.exile_wilderness.world.island;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Room for the Fortress of Solitude's three castles (docs/places/fortress-of-solitude.md, "The lieutenants' castles"):
 * each stands on an islet the fortress builds, 104 blocks out with a rim 20 across, joined by a bridge.
 */
class FortressSitingTest {
    /** The castles' islets, from Wayworks' fortress_castles: how far out their middles are and how far their rims reach. */
    private static final int OUT = 104, ISLET = 20;
    /** What the fortress's structure JSON keeps clear of other islands. */
    private static final int CLEAR = 132;

    @Test
    void theWholeComplexIsInsideWhatAStructureMaySpan() {
        assertTrue(OUT + ISLET <= FortressOfSolitude.REACH);
        assertTrue(FortressOfSolitude.REACH <= 8 * 16 - 4, "past the eight chunks a start is known to");
        assertTrue(CLEAR >= FortressOfSolitude.REACH, "another island's rim could reach a castle");
    }

    @Test
    void theFortressIslandNeverReachesAnIslet() {
        for (long seed = 0; seed < 2000; seed++) {
            int radius = 38 + (int) (seed % 4);
            IslandShape shape = new IslandShape(seed * 7919, radius, Math.max(3, Math.round(radius * 0.9f)));
            assertTrue(shape.extent() < OUT - ISLET, "seed " + seed + " reaches " + shape.extent());
        }
    }

    @Test
    void noOtherIslandStartsInTheGroundKeptClear() {
        assertTrue(Malignance.crowds(CLEAR, 150, 30, 0), "an island 150 off reaching 30 has its rim inside 132");
        assertTrue(Malignance.crowds(CLEAR, 131 + 12, 12, 60));
        assertFalse(Malignance.crowds(CLEAR, 162, 30, 0));
        assertFalse(Malignance.crowds(CLEAR, 40, 30, 300), "the overworld's islands far below are not beside it");
        assertFalse(Malignance.crowds(0, 10, 30, 0), "a source that keeps nothing clear crowds nobody out");
    }
}
