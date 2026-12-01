package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class EngineeringLedgerTest {
    @Test
    void firstMachineOfAKindPaysTheFirstsMultiplier() {
        EngineeringLedger l = new EngineeringLedger();
        assertEquals(10 * SkillRules.FIRST_MULTIPLIER, l.place("create:mechanical_press", 1L, 10));
        assertEquals(10, l.place("create:mechanical_press", 2L, 10));
    }

    @Test
    void placingAgainInTheSameSpotPaysNothing() {
        EngineeringLedger l = new EngineeringLedger();
        l.place("create:mechanical_press", 1L, 10);
        assertEquals(0, l.place("create:mechanical_press", 1L, 10));
        assertEquals(0, l.place("create:mechanical_mixer", 1L, 10));
    }

    @Test
    void eachRecipePaysOnceOnItsFirstRun() {
        EngineeringLedger l = new EngineeringLedger();
        assertEquals(8 * SkillRules.FIRST_MULTIPLIER, l.firstRun("create:pressing/iron_ingot", 8));
        assertEquals(0, l.firstRun("create:pressing/iron_ingot", 8));
        assertEquals(8 * SkillRules.FIRST_MULTIPLIER, l.firstRun("create:pressing/copper_ingot", 8));
    }

    @Test
    void aRepairPaysOncePerSpotApartFromItsBuild() {
        EngineeringLedger l = new EngineeringLedger();
        l.place("create:cogwheel", 1L, 3);
        assertEquals(3, l.repair(1L, 3));
        assertEquals(0, l.repair(1L, 3));
        assertEquals(3, l.repair(2L, 3));
        assertEquals(10 * SkillRules.FIRST_MULTIPLIER, l.place("create:mechanical_press", 2L, 10));
        assertEquals(0, l.repair(3L, 0));
    }

    @Test
    void zeroBaseXpRecordsNothing() {
        EngineeringLedger l = new EngineeringLedger();
        assertEquals(0, l.place("create:shaft", 1L, 0));
        assertEquals(50, l.place("create:mechanical_press", 1L, 10));
        assertEquals(0, l.firstRun("x", 0));
        assertTrue(l.recipesRun().isEmpty());
    }

    @Test
    void positionsAreBoundedOldestFirst() {
        EngineeringLedger l = new EngineeringLedger();
        for (long i = 0; i <= EngineeringLedger.MAX_POSITIONS; i++) l.place("m", i, 1);
        assertEquals(EngineeringLedger.MAX_POSITIONS, l.paidPositions().size());
        assertFalse(l.paidPositions().contains(0L));
    }

    @Test
    void rebuildsFromSavedLists() {
        EngineeringLedger l = EngineeringLedger.of(List.of("m"), List.of("r"), List.of(5L));
        assertEquals(0, l.place("m", 5L, 10));
        assertEquals(10, l.place("m", 6L, 10));
        assertEquals(0, l.firstRun("r", 3));
    }
}
