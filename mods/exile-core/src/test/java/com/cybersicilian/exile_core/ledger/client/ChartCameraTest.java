package com.cybersicilian.exile_core.ledger.client;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ChartCameraTest {
    private final ChartCamera camera = new ChartCamera();

    private void layout(int height, boolean focus) {
        camera.layout(330, 72, 262, height, 2, 3.5f, 44, 75, 20, 40, focus);
    }

    @Test void fitIncludesEveryEdgeAndFocusReturnsToThePickedStep() {
        for (int h : new int[]{125, 220, 402}) {
            camera.overview(true);
            layout(h, true);
            assertTrue(camera.x(2) >= 339 && camera.x(44) <= 583);
            assertTrue(camera.y(3.5f) >= 81 && camera.y(75) <= 72 + h - 9);
            camera.overview(false);
            layout(h, true);
            assertEquals(461, camera.x(20));
            assertEquals(72 + Math.round(h / 2f), camera.y(40));
        }
    }

    @Test void dragCanLeavePaperAndNeverPicksUnderTheCursor() {
        layout(125, true);
        assertFalse(camera.press(100, 100));
        assertFalse(camera.move(370, 105));
        assertTrue(camera.press(400, 100));
        assertTrue(camera.move(360, 105));
        assertEquals(421, camera.x(20));
        assertTrue(camera.move(-5000, 5000));
        assertEquals(574, camera.x(44));
        assertEquals(90, camera.y(3.5f));
        assertTrue(camera.release(410, 100, () -> fail("drag counted as pick")));
        assertFalse(camera.move(401, 100));
    }

    @Test void tapAndCancelledPress() {
        layout(220, true);
        int[] picks = {0};
        assertTrue(camera.press(380, 120));
        camera.move(381, 121);
        camera.release(381, 121, () -> picks[0]++);
        camera.press(380, 120);
        camera.cancel();
        assertFalse(camera.release(380, 120, () -> picks[0]++));
        assertEquals(1, picks[0]);
    }

    @Test void recipeArrivalPreservesManualPanAndCentersSmallTrees() {
        layout(220, true);
        camera.press(390, 160);
        camera.release(370, 170, () -> fail("drag counted as pick"));
        layout(126, false);
        assertEquals(441, camera.x(20));
        assertEquals(145, camera.y(40));
        camera.layout(330, 72, 262, 126, 0, 0, 0, 0, 0, 0, true);
        assertEquals(461, camera.x(0));
        assertEquals(135, camera.y(0));
    }
}
