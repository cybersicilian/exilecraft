package com.cybersicilian.exile.rules.lockpick;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BreakInsTest {
    /** A 2x2x2 room: open cells from (0,0,0) to (1,1,1). */
    private static Set<Pos> room() {
        Set<Pos> in = new HashSet<>();
        for (int x = 0; x < 2; x++) for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) in.add(new Pos(x, y, z));
        return in;
    }

    @Test
    void lockedOutIsABreakInEvenWhereNobodyElseOwnsTheBlock() {
        assertEquals(Optional.of(CrimeKind.BREAK_IN), BreakIns.kind(true, false));
        assertEquals(Optional.of(CrimeKind.BREAK_IN), BreakIns.kind(true, true));
    }

    @Test
    void breakingWhatSomeoneElseOwnsIsVandalism() {
        assertEquals(Optional.of(CrimeKind.VANDALISM), BreakIns.kind(false, true));
        assertEquals(Optional.empty(), BreakIns.kind(false, false));
    }

    @Test
    void wallsFloorAndRoofArePartOfTheBuilding() {
        Set<Pos> in = room();
        assertTrue(BreakIns.partOf(in, new Pos(2, 0, 0)), "a wall");
        assertTrue(BreakIns.partOf(in, new Pos(0, -1, 1)), "the floor");
        assertTrue(BreakIns.partOf(in, new Pos(1, 2, 1)), "the roof");
    }

    @Test
    void theOpenInsideAndBlocksAwayFromItAreNot() {
        Set<Pos> in = room();
        assertFalse(BreakIns.partOf(in, new Pos(0, 0, 0)), "open air inside");
        assertFalse(BreakIns.partOf(in, new Pos(2, 0, 2)), "a corner block touches the inside only on an edge");
        assertFalse(BreakIns.partOf(in, new Pos(5, 0, 0)), "a block down the street");
        assertFalse(BreakIns.partOf(Set.of(), new Pos(0, 0, 0)), "no building");
    }
}
