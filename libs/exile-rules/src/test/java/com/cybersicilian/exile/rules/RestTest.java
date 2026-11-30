package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Rested: a night in your own bed within the last two nights keeps the home bonus (#854). */
class RestTest {
    @Test
    void aMissedNightKeepsItTwoDropIt() {
        long slept = 10;
        assertTrue(Rest.rested(slept, 10), "the morning after a night at home");
        assertTrue(Rest.rested(slept, 11), "one missed night");
        assertFalse(Rest.rested(slept, 12), "two missed nights");
        assertTrue(Rest.rested(Rest.restOn(slept, 12), 12), "a slept night restores it");
    }

    @Test
    void unknownIsUnrestedAndTheFirstRestStamps() {
        assertFalse(Rest.rested(Rest.UNKNOWN, 0));
        assertEquals(5, Rest.restOn(Rest.UNKNOWN, 5));
        assertEquals(9, Rest.restOn(9, 7), "a rest never moves the stamp back");
    }

    @Test
    void aVigilHoldsOffOneMissedNight() {
        long slept = 10;
        long vigil = Rest.restOn(slept, 11); // drunk the day after the first missed night
        assertTrue(Rest.rested(vigil, 12), "held off");
        assertFalse(Rest.rested(vigil, 13), "only one");
    }

    @Test
    void unrestedHomeIsNeutral() {
        assertEquals(1.8, Rest.homeMultiplier(1.8, true), 1e-9);
        assertEquals(XpMultiplier.NEUTRAL, Rest.homeMultiplier(1.8, false), 1e-9);
        assertEquals(3, Rest.day(3 * Rest.TICKS_PER_DAY + 100));
        assertEquals(-1, Rest.day(-5));
    }
}
