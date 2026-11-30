package com.cybersicilian.exile_command.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FootprintTest {
    @Test
    void floodStopsSixBlocksFromThePost() {
        Footprint f = Footprint.flood(0, 0, 64, 0, 0, (x, z) -> true);
        assertTrue(f.covers(6, 64, 0));
        assertTrue(f.covers(0, 10, -6), "everything under the floor in its columns");
        assertFalse(f.covers(7, 64, 0), "past the cap round the post");
        assertFalse(f.covers(5, 64, 5), "the cap is round, not square");
        assertFalse(f.covers(0, 65, 0), "nothing above the floor");
    }

    @Test
    void capIsRoundThePostNotTheCommander() {
        Footprint f = Footprint.flood(4, 0, 64, 0, 0, (x, z) -> true);
        assertTrue(f.covers(-6, 64, 0));
        assertFalse(f.covers(10, 64, 0), "the commander standing off-centre doesn't move the cap");
    }

    @Test
    void floodFollowsOnlyJoinedFloor() {
        Footprint f = Footprint.flood(0, 0, 64, 0, 0, (x, z) -> z == 0 && x != 3);
        assertTrue(f.covers(2, 64, 0));
        assertFalse(f.covers(4, 64, 0), "a gap ends the floor");
        assertEquals(9, f.size(), "x from -6 to 2 along one row");
    }

    @Test
    void noFloorUnderfootIsNone() {
        assertSame(Footprint.NONE, Footprint.flood(0, 0, 64, 0, 0, (x, z) -> false));
        assertSame(Footprint.NONE, Footprint.flood(9, 0, 64, 0, 0, (x, z) -> true));
    }

    @Test
    void territoryIsAColumnCircle() {
        Territory t = new Territory(10, 10, 96);
        assertTrue(t.contains(10.5 + 96, 10.5));
        assertFalse(t.contains(10.5 + 70, 10.5 + 70));
        assertTrue(Territory.EVERYWHERE.contains(1e7, -1e7));
        assertFalse(new Territory(0, 0, 0).contains(3, 3));
    }
}
