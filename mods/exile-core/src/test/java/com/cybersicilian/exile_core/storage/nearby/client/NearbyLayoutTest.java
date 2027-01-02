package com.cybersicilian.exile_core.storage.nearby.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.ledger.client.InventoryFilters;
import com.cybersicilian.exile_core.ui.client.InventoryViews.Shelf;
import net.minecraft.client.renderer.Rect2i;
import org.junit.jupiter.api.Test;

class NearbyLayoutTest {
    @Test void fitsBelowCosmeticsAndReservesBackpackTabs() {
        for (int height : new int[]{240, 270, 360, 540}) {
            for (int rail : new int[]{0, 24}) {
                var strip = new Rect2i(221, (height - 182) / 2, 89, rail == 0 ? 104 : 86);
                var shelf = Shelf.below(strip, rail);
                var b = NearbyLayout.fit(360, height, 310, strip.getY(), shelf);
                assertEquals(221 + rail, b.x());
                assertEquals(strip.getY() + strip.getHeight() + 2, b.y());
                assertTrue(b.y() + b.height() <= height);
                assertEquals(4, b.columns());
                assertTrue(b.rows() > 0 && b.rows() <= 6);
                assertFalse(b.contains(220 + rail, b.y()));
                assertFalse(b.contains(b.x(), b.y() + b.height()));
            }
        }
    }

    @Test void freshCharacterAtMinimumGuiHeightStillGetsAScrollableRow() {
        int top = (240 - com.cybersicilian.exile_core.inventory.InventoryRows.of(0, 1).height()) / 2;
        var b = NearbyLayout.fit(320, 240, 312, top, new Shelf(223, top + 104));
        assertEquals(1, b.rows());
        assertTrue(b.y() + b.height() <= 240);
        assertEquals(1, b.clamp(1, 5));
    }

    @Test void vanillaAndShortScreensUseOnlyFreeSpace() {
        var plain = NearbyLayout.fit(640, 360, 405, 97, null);
        assertTrue(plain.x() > 405);
        assertEquals(5, plain.columns());
        assertEquals(6, plain.rows());
        var shortView = NearbyLayout.fit(640, 180, 405, 30, new Shelf(316, 134));
        assertTrue(shortView.x() > 405);
        assertTrue(shortView.y() + shortView.height() <= 180);
        assertNull(NearbyLayout.fit(320, 180, 305, 30, new Shelf(216, 134)));
    }

    @Test void buttonsNeverTakeItemsAndEveryScrollPositionIsReachable() {
        for (int width : new int[]{89, 104}) for (int rows = 1; rows <= 6; rows++) {
            var b = new NearbyLayout(12, 37, width, rows);
            for (int i = 0; i < InventoryFilters.COUNT; i++) {
                var x = b.filterX(i);
                var y = b.filterY();
                assertEquals(i, b.filter(x, y));
                assertEquals(i, b.filter(x + b.filterSize() - .01, y + b.filterSize() - .01));
                assertEquals(-1, b.cell(x, y));
                assertFalse(b.search(x, y));
                assertFalse(b.button(x, y));
            }
            assertTrue(b.star(b.x() + width - 12, b.y() + 8));
            assertTrue(b.clear(b.x() + width - 12, b.y() + 23));
            assertTrue(b.button(b.x() + 10, b.buttonY()));
            assertEquals(-1, b.cell(b.x() + 10, b.buttonY()));
            for (int i = 0; i < rows * b.columns(); i++) {
                int x = b.gridX() + i % b.columns() * 18, y = b.gridY() + i / b.columns() * 18;
                assertEquals(i, b.cell(x, y));
                assertEquals(i, b.cell(x + 17.99, y + 17.99));
                assertEquals(-1, b.filter(x, y));
                assertFalse(b.button(x, y));
            }
            assertEquals(0, b.clamp(99, 0));
            assertEquals(1, b.clamp(99, rows * b.columns() + 1));
        }
    }
}
