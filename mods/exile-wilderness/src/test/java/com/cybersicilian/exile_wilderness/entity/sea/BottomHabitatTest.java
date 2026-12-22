package com.cybersicilian.exile_wilderness.entity.sea;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BottomHabitatTest {
    @Test
    void deepWaterMustReachASolidFloor() {
        assertTrue(BottomHabitat.contains(-901, d -> d < 8, d -> d == 8));
        assertTrue(BottomHabitat.contains(-901, d -> d == 0, d -> d == 1));
        assertFalse(BottomHabitat.contains(-900, d -> true, d -> d == 1));
        assertFalse(BottomHabitat.contains(-901, d -> true, d -> d == 9));
        assertFalse(BottomHabitat.contains(-901, d -> d != 3, d -> d == 4));
        assertFalse(BottomHabitat.contains(-901, d -> false, d -> d == 1));
    }
}
