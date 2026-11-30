package com.cybersicilian.exile_core.hud.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HudWingLayoutTest {
    @Test
    void wingsFlankTheHotbarClearOfTheOffHandAndAttackIndicator() {
        HudWingLayout.Placement at = HudWingLayout.place(640, 360, 60, 30);   // 1920x1080 at GUI scale 3
        assertFalse(at.above());
        assertEquals(320 - 91 - 29 - HudWingLayout.GAP, at.leftEdge());
        assertEquals(320 + 91 + 29 + HudWingLayout.GAP, at.rightEdge());
        assertEquals(360 - HudWingLayout.MARGIN, at.bottom());
        assertEquals(HudWingLayout.MAX_BAR, at.barW());   // plenty of room: bars at their longest
    }

    @Test
    void barsShrinkToTheRoomThereIs() {
        HudWingLayout.Placement at = HudWingLayout.place(480, 270, 80, 30);   // 1920x1080 at GUI scale 4
        assertFalse(at.above());
        assertEquals(240 - 120 - HudWingLayout.GAP - HudWingLayout.MARGIN - 80, at.barW());
        assertTrue(at.leftEdge() - 80 - at.barW() >= HudWingLayout.MARGIN);   // the left wing stays on screen
    }

    @Test
    void aNarrowWindowStacksTheWingsAboveTheHotbar() {
        HudWingLayout.Placement at = HudWingLayout.place(320, 240, 70, 30);
        assertTrue(at.above());
        assertEquals(159, at.leftEdge());
        assertEquals(161, at.rightEdge());
        assertEquals(240 - HudWingLayout.HOTBAR_H - HudWingLayout.GAP, at.bottom());
        assertTrue(at.barW() >= HudWingLayout.MIN_BAR);
    }

    @Test
    void stackedRowsHaveGapsOnlyBetweenThem() {
        assertEquals(0, HudWingLayout.stack(0, 7, 2));
        assertEquals(7, HudWingLayout.stack(1, 7, 2));
        assertEquals(16, HudWingLayout.stack(2, 7, 2));
    }

    @Test
    void rightWingStripsGrowOutward() {
        assertEquals(100 + 2, HudStripLayout.iconXOutward(100, 2, 0));
        assertEquals(100 + 2 + HudStripLayout.COLUMN, HudStripLayout.iconXOutward(100, 2, 1));
    }
}
