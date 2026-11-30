package com.cybersicilian.exile.rules.automata;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AutomatonTest {
    @Test
    void windingFillsUpToCapacityFromWholeMana() {
        assertEquals(100, Automaton.wind(0, 250.7));
        assertEquals(40, Automaton.wind(60, 100));
        assertEquals(12, Automaton.wind(0, 12.9));
        assertEquals(0, Automaton.wind(100, 50));
        assertEquals(0, Automaton.wind(0, 0.5));
    }

    @Test
    void spendingNeverGoesBelowEmpty() {
        assertEquals(99, Automaton.spend(100, 1));
        assertEquals(0, Automaton.spend(1, 5));
        assertEquals(10, Automaton.spend(10, -3));
    }

    @Test
    void theWorkClockChargesOneRPerMinuteAndCarriesTheRest() {
        int[] a = Automaton.clock(0, 20);
        assertArrayEquals(new int[] {0, 20}, a);
        int[] b = Automaton.clock(1190, 20);
        assertArrayEquals(new int[] {1, 10}, b);
        int[] c = Automaton.clock(0, Automaton.TICKS_PER_R * 3 + 5);
        assertArrayEquals(new int[] {3, 5}, c);
    }

    @Test
    void aFullCellIsAboutAHundredMinutesOfWork() {
        assertEquals(100, Automaton.minutesLeft(Automaton.CAPACITY));
        assertEquals(0, Automaton.minutesLeft(-4));
    }
}
