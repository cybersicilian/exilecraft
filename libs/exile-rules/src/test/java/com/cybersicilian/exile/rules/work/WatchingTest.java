package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class WatchingTest {
    @Test
    void aMasterTeachesANovice() {
        Watching.Lesson l = Watching.lesson(40, 10, 1, 0);
        assertTrue(l.teaches());
        assertEquals(3.0, l.craftXp(), 1e-9, "a gap of 30 is three times the base");
        assertEquals(Watching.OBSERVATION_XP, l.observationXp(), 1e-9);
    }

    @Test
    void anEqualOrWorseArtisanTeachesNothing() {
        assertFalse(Watching.lesson(20, 20, 99, 0).teaches());
        assertFalse(Watching.lesson(10, 30, 99, 0).teaches());
        assertEquals(0, Watching.lesson(10, 30, 99, 0).observationXp(), "nothing to see, nothing to observe");
    }

    @Test
    void watchingStopsShortOfTheArtisan() {
        assertFalse(Watching.lesson(20, 20 - Watching.GAP + 1, 1, 0).teaches());
        assertTrue(Watching.lesson(20, 20 - Watching.GAP, 1, 0).teaches());
    }

    @Test
    void aGrandmasterTeachesNoMoreThanTheCap() {
        assertEquals(Watching.lesson(31, 1, 1, 0).craftXp(), Watching.lesson(99, 1, 1, 0).craftXp(), 1e-9);
    }

    @Test
    void observationDoublesItAtTheTop() {
        assertEquals(2 * Watching.lesson(30, 10, 1, 0).craftXp(), Watching.lesson(30, 10, 99, 0).craftXp(), 1e-9);
    }

    @Test
    void theSameArtisanTeachesLessThroughTheDay() {
        double first = Watching.lesson(50, 10, 1, 0).craftXp();
        assertEquals(first / 2, Watching.lesson(50, 10, 1, Watching.HALF_AT).craftXp(), 1e-9);
        assertFalse(Watching.lesson(50, 10, 1, Watching.DAILY_STROKES).teaches());
    }

    @Test
    void theGazeMustFallOnTheWork() {
        assertTrue(Watching.looksAt(1, 0, 0, 4, 0.5, 0));
        assertFalse(Watching.looksAt(0, 0, 1, 4, 0, 0), "looking away");
        assertFalse(Watching.looksAt(1, 0, 0, Watching.RANGE + 1, 0, 0), "too far");
    }
}
