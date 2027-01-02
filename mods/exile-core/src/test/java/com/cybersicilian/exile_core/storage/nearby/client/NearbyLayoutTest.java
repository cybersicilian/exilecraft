package com.cybersicilian.exile_core.storage.nearby.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.ledger.client.InventoryFilters;
import org.junit.jupiter.api.Test;

class NearbyLayoutTest {
    @Test void opensBeyondTheFullStripAndStaysInsideTheWindow() {
        for (int height : new int[]{180, 240, 270, 360, 540}) {
            for (int right : new int[]{310, 405, 471, 530, 545, 595}) {
                var b = NearbyLayout.fit(640, height, right, (height - 182) / 2, (height + 182) / 2);
                if (640 - right >= 95) assertTrue(b.x() >= right + 3);
                else assertEquals(640 - 3, b.x() + b.width());
                assertTrue(b.y() >= 3 && b.y() + b.height() <= height - 3);
                assertTrue(b.rows() > 0 && b.rows() <= 7);
                assertTrue(b.x() + b.width() <= 637);
                assertFalse(b.contains(b.x() - 1, b.y()));
                assertFalse(b.contains(b.x(), b.y() + b.height()));
            }
        }
    }

    @Test void smallWindowsUseTheOuterEdgeAndKeepStorageScrollable() {
        var wide = NearbyLayout.fit(640, 360, 471, 89, 271);
        assertEquals(6, wide.columns());
        assertEquals(7, wide.rows());
        assertEquals(79, wide.y());
        var b = NearbyLayout.fit(320, 240, 312, 47, 193);
        assertEquals(4, b.columns());
        assertEquals(317, b.x() + b.width());
        assertTrue(b.y() >= 47 + 7);
        assertEquals(1, b.clamp(1, b.rows() * b.columns() + 1));
        assertNull(NearbyLayout.fit(320, 80, 312, 47, 193));
    }

    @Test void buttonsNeverTakeItemsAndEveryScrollPositionIsReachable() {
        for (int width : new int[]{89, 104, 120}) for (int rows = 1; rows <= 7; rows++) {
            var b = new NearbyLayout(12, 37, width, rows);
            for (int i = 0; i < InventoryFilters.COUNT; i++) {
                var x = b.filterX(i);
                var y = b.filterY();
                assertEquals(i, b.filter(x, y));
                assertEquals(i, b.filter(x + b.filterSize() - .01, y + b.filterSize() - .01));
                assertEquals(-1, b.cell(x, y));
                assertFalse(b.search(x, y));
                assertFalse(b.button(x, y));
                assertTrue(b.filterY() + b.filterSize() <= b.gridY());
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
                assertTrue(b.filterY() + b.filterSize() <= b.gridY());
            }
            assertEquals(0, b.clamp(99, 0));
            assertEquals(1, b.clamp(99, rows * b.columns() + 1));
        }
    }
}
