package com.cybersicilian.exile_core.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SprintDirectionTest {
    @Test void sprintKeyAcceptsEveryDirectionAndStopsAtRest() {
        for (int forward = -1; forward <= 1; forward++) {
            for (int left = -1; left <= 1; left++) {
                boolean moving = forward != 0 || left != 0;
                assertEquals(moving, SprintDirection.start(forward, left, true));
                assertEquals(moving, SprintDirection.moving(forward, left));
                assertFalse(SprintDirection.start(forward, left, false));
            }
        }
        assertTrue(SprintDirection.start(-0.6f, 0.6f, true));
        assertFalse(SprintDirection.start(-0.3f, 0.3f, true));
        assertFalse(SprintDirection.start(0, 0.79f, true));
        assertTrue(SprintDirection.start(0, 0.8f, true));
    }

    @Test void jumpBoostTracksTravelWithoutChangingStrength() {
        assertEquals(30f, SprintDirection.jumpYaw(30, 0, 0));
        assertEquals(30f, SprintDirection.jumpYaw(30, 1, 0));
        assertEquals(-60f, SprintDirection.jumpYaw(30, 0, 1));
        assertEquals(120f, SprintDirection.jumpYaw(30, 0, -1));
        assertEquals(-150f, SprintDirection.jumpYaw(30, -1, 0));
        assertEquals(-105f, SprintDirection.jumpYaw(30, -1, 1));
        assertEquals(75f, SprintDirection.jumpYaw(30, 1, -1));
    }
}
