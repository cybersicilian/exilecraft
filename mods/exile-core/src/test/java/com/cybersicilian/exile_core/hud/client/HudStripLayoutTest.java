package com.cybersicilian.exile_core.hud.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class HudStripLayoutTest {
    private static final int PAD = 3, INSET = 2;

    @Test
    void rowsFitThePlateAndNeverDropBelowOne() {
        assertEquals(3, HudStripLayout.rows(36, PAD));   // (36 - 6 + 2) / 10
        assertEquals(1, HudStripLayout.rows(4, PAD));
        assertEquals(1, HudStripLayout.rows(0, PAD));
    }

    @Test
    void eachGroupStartsItsOwnColumn() {
        assertEquals(1, HudStripLayout.columnsOf(3, 3));
        assertEquals(2, HudStripLayout.columnsOf(4, 3));
        assertEquals(0, HudStripLayout.columnsOf(0, 3));
        // armour of 4 (2 columns) and one curio (its own column), not 5 badges packed in 2
        assertEquals(3, HudStripLayout.columns(List.of(4, 1), 3));
    }

    @Test
    void widthIsZeroWithNothingAndGrowsByAColumnEach() {
        assertEquals(0, HudStripLayout.width(0, PAD, INSET));
        int one = HudStripLayout.width(1, PAD, INSET);
        assertEquals(1 * 10 - 2 + PAD * 2 + INSET * 2, one);
        assertEquals(one + HudStripLayout.COLUMN, HudStripLayout.width(2, PAD, INSET));
    }

    @Test
    void columnsGoLeftwardAndRowsDown() {
        assertEquals(100 - PAD - 8, HudStripLayout.iconX(100, PAD, 0));
        assertEquals(HudStripLayout.iconX(100, PAD, 0) - HudStripLayout.COLUMN, HudStripLayout.iconX(100, PAD, 1));
        assertEquals(20 + PAD, HudStripLayout.iconY(20, PAD, 0));
        assertEquals(20 + PAD + 2 * HudStripLayout.ROW, HudStripLayout.iconY(20, PAD, 2));
    }

    @Test
    void theWearBarShowsOnlyForAPartlyWornPieceAndFillsByWhatIsLeft() {
        assertFalse(HudStripLayout.showsBar(1f));
        assertFalse(HudStripLayout.showsBar(-1f));
        assertTrue(HudStripLayout.showsBar(0f));
        assertTrue(HudStripLayout.showsBar(0.5f));
        assertEquals(0, HudStripLayout.barFill(0f));
        assertEquals(4, HudStripLayout.barFill(0.5f));
        assertEquals(1, HudStripLayout.barFill(0.1f));
    }

    @Test
    void aCooldownDarkensRoundedUpAndClamped() {
        assertEquals(0, HudStripLayout.cooldownHeight(0f));
        assertEquals(1, HudStripLayout.cooldownHeight(0.01f));
        assertEquals(4, HudStripLayout.cooldownHeight(0.5f));
        assertEquals(8, HudStripLayout.cooldownHeight(2f));
    }
}
