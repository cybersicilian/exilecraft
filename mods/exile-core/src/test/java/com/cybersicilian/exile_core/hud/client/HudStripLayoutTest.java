package com.cybersicilian.exile_core.hud.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HudStripLayoutTest {
    @Test
    void soundGearShowsNothing() {
        assertFalse(HudStripLayout.needed(1f, 0f));
        assertFalse(HudStripLayout.needed(0.25f, 0f));
        assertFalse(HudStripLayout.needed(HudBadge.NO_BAR, 0f));
        assertTrue(HudStripLayout.needed(0.2f, 0f));
        assertTrue(HudStripLayout.needed(0f, 0f));
        assertTrue(HudStripLayout.needed(HudBadge.NO_BAR, 0.5f));
    }

    @Test
    void badgesStackInTwosOutward() {
        assertEquals(100, HudStripLayout.x(100, 0));
        assertEquals(100, HudStripLayout.x(100, 1));
        assertEquals(100 + HudStripLayout.STEP, HudStripLayout.x(100, 2));
        assertEquals(50 - HudStripLayout.ICON, HudStripLayout.y(50, 0));
        assertEquals(50 - HudStripLayout.ICON - HudStripLayout.STEP, HudStripLayout.y(50, 1));
        assertEquals(HudStripLayout.y(50, 0), HudStripLayout.y(50, 2));
    }

    @Test
    void theWearBarShowsOnlyForAPartlyWornPieceAndFillsByWhatIsLeft() {
        assertFalse(HudStripLayout.showsBar(1f));
        assertFalse(HudStripLayout.showsBar(-1f));
        assertTrue(HudStripLayout.showsBar(0f));
        assertEquals(0, HudStripLayout.barFill(0f));
        assertEquals(5, HudStripLayout.barFill(0.5f));
        assertEquals(1, HudStripLayout.barFill(0.1f));
    }

    @Test
    void aCooldownDarkensRoundedUpAndClamped() {
        assertEquals(0, HudStripLayout.cooldownHeight(0f));
        assertEquals(1, HudStripLayout.cooldownHeight(0.01f));
        assertEquals(5, HudStripLayout.cooldownHeight(0.5f));
        assertEquals(10, HudStripLayout.cooldownHeight(2f));
    }
}
