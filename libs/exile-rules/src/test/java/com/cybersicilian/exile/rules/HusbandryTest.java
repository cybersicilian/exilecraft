package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HusbandryTest {
    @Test
    void onlyAFedAdultWithAnEggDueVisitsTheCoop() {
        assertTrue(Husbandry.coopVisit(true, true, false, 200));
        assertTrue(Husbandry.coopVisit(true, true, false, 1));
        assertFalse(Husbandry.coopVisit(true, true, false, 201));
        assertFalse(Husbandry.coopVisit(true, true, false, -1));
        assertFalse(Husbandry.coopVisit(false, true, false, 1));
        assertFalse(Husbandry.coopVisit(true, false, false, 1));
        assertFalse(Husbandry.coopVisit(true, true, true, 1));
    }

    @Test
    void anAnimalThatNeverAteIsNotFed() {
        assertFalse(Husbandry.fed(Husbandry.NEVER, 0));
        assertFalse(Husbandry.fed(Husbandry.NEVER, 1_000));
    }

    @Test
    void eatingTodayFeedsItToday() {
        long today = 42;
        assertTrue(Husbandry.fed(Husbandry.ate(today), today));
        assertEquals(today, Husbandry.ate(today));
    }

    @Test
    void yesterdaysMealDoesNotCount() {
        assertEquals(1, Husbandry.FED_DAYS, "draft: only the day it ate");
        assertFalse(Husbandry.fed(41, 42));
        assertFalse(Husbandry.fed(0, 365));
    }

    @Test
    void aClockSetBackMeansItEatsAgain() {
        assertFalse(Husbandry.fed(50, 10), "last fed after today: the clock went back");
        assertTrue(Husbandry.fed(Husbandry.ate(10), 10));
    }

    @Test
    void dayZeroWorks() {
        assertTrue(Husbandry.fed(0, 0));
        assertFalse(Husbandry.fed(0, 1));
    }

    @Test
    void aStableMealKeepsTwoDays() {
        assertTrue(Husbandry.fed(10, 11, 2));
        assertFalse(Husbandry.fed(10, 12, 2));
        assertFalse(Husbandry.fed(12, 11, 2));
    }
}
