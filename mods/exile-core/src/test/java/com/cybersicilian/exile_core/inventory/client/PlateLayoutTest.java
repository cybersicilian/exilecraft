package com.cybersicilian.exile_core.inventory.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.ui.client.InventoryTab;
import org.junit.jupiter.api.Test;

class PlateLayoutTest {
    @Test void sideControlsFitWithAndWithoutTheLevelAndLongNames() {
        for (int width : new int[]{176, 212, 248}) for (int gem : new int[]{0, 21}) {
            for (int name = 0; name <= PlateLayout.nameRoom(width, gem); name++) {
                for (int label : new int[]{35, 38, 100}) {
                    var b = PlateLayout.fit(83, 40, width, name, gem, label);
                    assertEquals(30, b.y());
                    assertTrue(b.tabX(true) >= 83);
                    assertTrue(b.tabX(true) + b.tabWidth() < b.x());
                    assertTrue(b.tabX(false) > b.x() + b.width());
                    assertTrue(b.tabX(false) + b.tabWidth() <= 83 + width);
                    assertEquals(83 + (width - b.width()) / 2, b.x());
                    if (b.labels()) assertTrue(b.tabWidth() >= label + 14);
                }
            }
        }
    }

    @Test void switchesToSymbolsAsAPairAndNeverClipsAboveTheScreen() {
        assertTrue(PlateLayout.fit(20, 30, 176, 28, 21, 38).labels());
        var tight = PlateLayout.fit(20, -7, 176, 78, 21, 38);
        assertFalse(tight.labels());
        assertEquals(0, tight.y());
    }

    @Test void tabsToggleIndependentlyAndSearchAlwaysExpandsRecipes() {
        InventoryTab.reset();
        var left = InventoryTab.RECIPES;
        var right = InventoryTab.NEARBY;
        try {
            assertFalse(left.expanded());
            assertFalse(right.expanded());
            right.toggle();
            assertFalse(left.expanded());
            left.expand();
            left.expand();
            assertTrue(left.expanded());
            assertTrue(right.expanded());
            left.toggle();
            assertFalse(left.expanded());
            assertTrue(right.expanded());
            right.toggle();
            assertFalse(right.expanded());
        } finally {
            InventoryTab.reset();
        }
    }
}
