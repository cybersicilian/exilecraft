package com.cybersicilian.exile_core.hints.client;

import static org.junit.jupiter.api.Assertions.*;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

class CardFocusTest {
    private static float distance(float x, float y, float w) {
        return HintCards.distanceSquared(new Vector4f(x, y, 0, w), 0.2f, 0.1f, 2);
    }

    @Test void ordersByScreenDistanceAcrossDepthAndWideScreens() {
        assertEquals(0, distance(0, 0, 1));
        assertTrue(distance(0.5f, 0, 4) < distance(0, 0.3f, 1));
        assertTrue(distance(0.2f, 0, 1) > distance(0, 0.3f, 1));
    }

    @Test void partiallyVisibleCardsCanCloseButHiddenOnesLeaveRecallAlone() {
        assertTrue(Float.isFinite(distance(-1.1f, 0, 1)));
        assertTrue(Float.isFinite(distance(0, 1.05f, 1)));
        assertEquals(Float.POSITIVE_INFINITY, distance(1.3f, 0, 1));
        assertEquals(Float.POSITIVE_INFINITY, distance(0, -1.2f, 1));
        assertEquals(Float.POSITIVE_INFINITY, distance(0, 0, 0));
        assertEquals(Float.POSITIVE_INFINITY, distance(0, 0, -1));
    }
}
