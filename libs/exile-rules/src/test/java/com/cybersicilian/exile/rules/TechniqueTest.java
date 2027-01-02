package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class TechniqueTest {
    @Test void eitherWayTheFirstAttemptIsPlayableAndPracticeNeverHurts() {
        int hold = 20, window = 4;
        double dot = 1;
        for (int level = 0; level <= 120; level++) {
            int h = Technique.ticks(level, 20, 10);
            int w = Technique.ticks(level, 4, 9);
            double d = Technique.facing(level, 18, 45);
            assertTrue(h <= hold && h >= 10);
            assertTrue(w >= window && w <= 9);
            assertTrue(d <= dot && d > .7);
            window = w;
            hold = h;
            dot = d;
        }
        assertEquals(20, Technique.ticks(1, 20, 10));
        assertEquals(10, hold);
        assertEquals(9, window);
        assertEquals(Math.sqrt(.5), dot, .00001);
        assertThrows(IllegalArgumentException.class, () -> Technique.ticks(1, 0, 12));
        assertThrows(IllegalArgumentException.class, () -> Technique.facing(1, 0, 45));
    }
}
