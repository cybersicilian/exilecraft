package com.cybersicilian.exile.rules.crime;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class InmateRulesTest {
    @Test
    void aCellHasItsPrisonerOnlyWhileAPlayerServesInsideIt() {
        assertTrue(InmateRules.kept(true, true, true));
        assertFalse(InmateRules.kept(false, true, true), "served, pardoned or broken out: the cell is empty");
        assertFalse(InmateRules.kept(true, false, true), "logged out: nobody is in the cell");
        assertFalse(InmateRules.kept(true, true, false), "outside it, a breakout the next count will find");
    }

    @Test
    void yardRulesTurnsThePrisonerOnWhoeverStruckACellmateWithThePerk() {
        assertTrue(InmateRules.sides(true, true, false, false));
        assertFalse(InmateRules.sides(true, false, false, false), "no perk, no friend");
        assertFalse(InmateRules.sides(false, true, false, false), "not serving in this cell");
        assertFalse(InmateRules.sides(true, true, true, false), "never against itself");
        assertFalse(InmateRules.sides(true, true, false, true), "two yard mates quarrel alone");
    }

    @Test
    void thePrisonerNeverFollowsAFoeOutOfTheCell() {
        assertTrue(InmateRules.keepsAfter(true, true, InmateRules.REACH));
        assertFalse(InmateRules.keepsAfter(true, true, InmateRules.REACH + 0.5));
        assertFalse(InmateRules.keepsAfter(false, true, 1));
        assertFalse(InmateRules.keepsAfter(true, false, 1));
    }

    @Test
    void everyLineIsSaidBeforeOneRepeats() {
        for (long seed : new long[] {0, 3, -7, Long.MIN_VALUE, Long.MAX_VALUE}) {
            Set<Integer> said = new HashSet<>();
            for (int i = 0; i < InmateRules.LINES; i++) {
                int line = InmateRules.line(seed, i);
                assertTrue(line >= 1 && line <= InmateRules.LINES, "line " + line);
                said.add(line);
            }
            assertEquals(InmateRules.LINES, said.size(), "seed " + seed);
        }
        assertEquals(InmateRules.line(5, 0), InmateRules.line(5, InmateRules.LINES));
        assertEquals(InmateRules.line(5, 0), InmateRules.line(5, -3), "a negative count asks the first line");
    }
}
