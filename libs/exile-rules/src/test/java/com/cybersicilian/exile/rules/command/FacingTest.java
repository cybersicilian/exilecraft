package com.cybersicilian.exile.rules.command;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FacingTest {
    @Test
    void turnsComeRoundAfterAFullTurn() {
        assertEquals(0, Facing.turns(4));
        assertEquals(3, Facing.turns(-1), "a turn back from north is west");
        assertEquals(1, Facing.next(0));
        assertEquals(0, Facing.next(3), "the peg comes back to north after west");
    }

    @Test
    void aPieceSitsAcrossTheLineItIsPlannedAlong() {
        assertEquals(0, Facing.across(6, 0), "a wall along x: north already faces through it");
        assertEquals(1, Facing.across(0, -5), "a wall along z: one quarter turn");
        assertEquals(0, Facing.across(0, 0), "a click takes no turn");
        assertEquals(1, Facing.across(2, 3), "a shallow diagonal goes by its longer side");
    }

    @Test
    void thePegTurnsOnFromAcrossTheLine() {
        assertEquals(2, Facing.along(0, 4, 1));
        assertEquals(0, Facing.along(0, 4, 3), "west plus one along z is north again");
        assertEquals("south", Facing.compass(Facing.along(5, 0, 2)));
        assertEquals("west", Facing.compass(-1));
    }
}
