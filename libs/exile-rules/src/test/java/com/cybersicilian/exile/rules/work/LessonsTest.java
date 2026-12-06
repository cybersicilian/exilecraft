package com.cybersicilian.exile.rules.work;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LessonsTest {
    @Test
    void aMasterSellsALessonByTheirLevel() {
        Lessons.Lesson l = Lessons.offer(40, 10, 1.0);
        assertTrue(l.offered());
        assertEquals(75, l.xp(), 1e-9, "a gap of 30 is three times the base");
        assertEquals(80, l.price(), "two copper a level of the teacher");
    }

    @Test
    void nobodyTeachesWhatTheyDontKnowBetter() {
        assertFalse(Lessons.offer(20, 20, 1).offered());
        assertFalse(Lessons.offer(20, 16, 1).offered(), "within five levels: nothing to teach");
        assertTrue(Lessons.offer(20, 15, 1).offered());
    }

    @Test
    void thePriceFollowsThePriceLevel() {
        assertEquals(88, Lessons.offer(40, 10, 1.1).price());
    }

    @Test
    void aLessonIsWorthALongWatch() {
        assertTrue(Lessons.offer(30, 10, 1).xp() > 20 * Watching.lesson(30, 10, 1, 0).craftXp());
    }
}
