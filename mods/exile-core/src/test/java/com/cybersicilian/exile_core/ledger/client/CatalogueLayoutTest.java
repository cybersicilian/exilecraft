package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.CatalogueLayout.Part.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CatalogueLayoutTest {
    @Test void keepsBothSidesOfInventoryUsable() {
        var wide = CatalogueLayout.fit(640, 360, 162, 557, 89, 271);
        assertEquals(8, wide.columns());
        assertEquals(7, wide.rows());
        assertTrue(wide.x() + wide.width() < 162);
        var nested = CatalogueLayout.fit(640, 360, 140, 471, 89, 271);
        assertTrue(nested.x() + nested.width() < 140);
        var right = CatalogueLayout.fit(427, 240, 55, 344, 29, 211);
        assertEquals(3, right.columns());
        assertTrue(right.x() > 344);
        assertTrue(CatalogueLayout.fit(320, 240, 8, 287, 10, 230).tab());
        assertNull(CatalogueLayout.fit(320, 240, 15, 301, 15, 225));
    }

    @Test void scaledAndTallInventoriesStayOnScreenAndClearOfReservedEdges() {
        int[] widths = {320, 360, 427, 480, 640, 854, 960, 1280};
        for (int w : widths) for (int height : new int[] {180, 240, 360, 540}) {
            for (int extra = 0; extra <= 150; extra += 5) for (int buffs : new int[]{0, 28, 50}) {
                int margin = (w - 216 - extra) / 2;
                int left = margin >= 28 ? margin - 28 : margin;
                int right = w - margin + (margin >= 107 ? 107 : 0) + buffs;
                var b = CatalogueLayout.fit(w, height, left, right, (height - 254) / 2, (height + 254) / 2);
                if (b == null) continue;
                assertTrue(b.x() >= 0 && b.y() >= 0);
                assertTrue(b.x() + b.width() <= w && b.y() + b.height() <= height);
                assertTrue(b.x() + b.width() <= left || b.x() >= right);
                for (int i = 0; i < b.capacity(); i++) {
                    assertEquals(i, b.cell(b.cellX(i), b.cellY(i)));
                    assertEquals(i, b.cell(b.cellX(i) + 17.99, b.cellY(i) + 17.99));
                    assertEquals(CELL, b.hit(b.cellX(i), b.cellY(i)));
                }
            }
        }
    }

    @Test void foldLeavesOnlyAReopenableHeaderAndKeepsTheSameTarget() {
        for (int cols = 3; cols <= 9; cols++) {
            var b = new CatalogueLayout(12, 36, cols, 5);
            int x = b.x() + b.width() - 28, y = b.y() + 10;
            assertEquals(FOLD, b.hit(x, y));
            var folded = b.fold();
            assertTrue(folded.collapsed());
            assertFalse(folded.tab());
            assertEquals(0, folded.capacity());
            assertEquals(FOLD, folded.hit(x, y));
            assertEquals(FOLD, folded.hit(b.x() + 8, y));
            assertEquals(OUTSIDE, folded.hit(b.cellX(0), b.cellY(0)));
            assertEquals(-1, folded.cell(b.cellX(0), b.cellY(0)));
            assertEquals(-1, folded.filter(b.filterX(0), b.filterY(0)));
        }
        var tab = new CatalogueLayout(10, 12, 0, 0);
        assertEquals(BOOK, tab.fold().hit(12, 14));
    }

    @Test void searchButtonsAndGuttersNeverCountAsItems() {
        var b = new CatalogueLayout(10, 10, 3, 6);
        assertEquals(OUTSIDE, b.hit(9.99, 45));
        assertEquals(OUTSIDE, b.hit(76, 45));
        assertEquals(BOOK, b.hit(20, 19));
        assertEquals(MARKS, b.hit(64, 19));
        assertEquals(SEARCH, b.hit(20, 32));
        assertEquals(CLEAR, b.hit(64, 32));
        assertEquals(PANEL, b.hit(15.99, 45));
        assertEquals(-1, b.cell(16, 44.99));
        assertEquals(-1, b.cell(70, 45));
        assertEquals(PREVIOUS, b.hit(20, b.y() + b.height() - 10));
        assertEquals(NEXT, b.hit(65, b.y() + b.height() - 10));
        assertEquals(-1, b.cell(65, b.y() + b.height() - 10));
    }

    @Test void filtersWrapWithoutTakingInventoryOrSearchClicks() {
        for (int cols = 3; cols <= 9; cols++) {
            var b = new CatalogueLayout(8, 21, cols, 5);
            for (int i = 0; i < CatalogueLayout.FILTERS; i++) {
                int x = b.filterX(i), y = b.filterY(i);
                assertEquals(FILTER, b.hit(x, y));
                assertEquals(i, b.filter(x + 17.99, y + 17.99));
                assertEquals(-1, b.cell(x + 8, y + 8));
                assertTrue(x >= b.x() && x + 18 <= b.x() + b.width());
                assertTrue(y >= b.y() + 33 && y + 18 < b.gridY());
            }
            assertEquals(CELL, b.hit(b.cellX(0), b.cellY(0)));
            assertEquals(-1, b.filter(b.cellX(0), b.cellY(0)));
        }
    }

    @Test void anIncompleteRescanDoesNotForgetTheReturnPosition() {
        var c = new CatalogueCursor();
        var b = new CatalogueLayout(0, 0, 5, 6);
        c.scroll(b, 201, 12);
        assertEquals(60, c.start(b, 201, true));
        assertEquals(0, c.start(b, 0, false));
        assertEquals(10, c.start(b, 39, false));
        assertEquals(60, c.start(b, 201, true));
        assertEquals(10, c.start(b, 39, true));
        assertEquals(10, c.start(b, 201, true));
        c.reset();
        assertEquals(0, c.start(b, 201, true));
    }

    @Test void keyboardSelectionAndPagingStayInsidePartialRows() {
        var c = new CatalogueCursor();
        var b = new CatalogueLayout(0, 0, 4, 3);
        c.move(b, 0, 4);
        assertEquals(-1, c.selected());
        c.move(b, 17, 4);
        assertEquals(0, c.selected());
        c.move(b, 17, 12);
        assertEquals(4, c.start(b, 17, true));
        c.move(b, 17, 12);
        assertEquals(16, c.selected());
        assertEquals(8, c.start(b, 17, true));
        c.scroll(b, 17, 3);
        assertEquals(-1, c.selected());
        assertEquals(8, c.start(b, 17, true));
        c.scroll(b, 17, -3);
        assertEquals(0, c.start(b, 17, true));
    }
}
