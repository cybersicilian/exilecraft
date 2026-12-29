package com.cybersicilian.exile_core.shop.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class OfferGridTest {
    @Test
    void smallAndSparsePricesKeepOneColumn() {
        for (long price : new long[] {0, 21, 9999, 10_001, 1_010_000, 1_000_001}) {
            assertEquals(1, OfferGrid.span(price));
        }
        for (long price : new long[] {10_101, 1_010_001, 99_999_999, Long.MAX_VALUE}) {
            assertEquals(2, OfferGrid.span(price));
        }
    }

    @Test
    void theSameGeometryIsReusedUntilAnIndexChangesSideWidthOrVisibility() {
        OfferGrid grid = new OfferGrid();
        int[] widths = {1, -1, 1};
        var first = grid.layout(3, i -> widths[i]);
        for (int frame = 0; frame < 100; frame++) assertSame(first, grid.layout(3, i -> widths[i]));
        widths[1] = 1;
        var sale = grid.layout(3, i -> widths[i]);
        assertNotSame(first, sale);
        assertEquals(1, sale.labels().size());
        widths[1] = 2;
        var wide = grid.layout(3, i -> widths[i]);
        assertNotSame(sale, wide);
        widths[1] = 0;
        var filtered = grid.layout(3, i -> widths[i]);
        assertEquals(2, filtered.tiles().size());
        assertEquals(2, filtered.at(45, 15));
        assertEquals(0, grid.layout(0, i -> 0).height());
    }

    @Test
    void wideTilesWrapAndBothHalvesSelectTheOriginalOffer() {
        int[] widths = {1, 1, -2, 1, 1, 2, 1};
        var layout = new OfferGrid().layout(widths.length, i -> widths[i]);
        assertEquals(2, layout.labels().size());
        assertEquals(-1, layout.at(140, 16));
        assertEquals(5, layout.at(8, 43));
        assertEquals(5, layout.at(65, 43));
        assertEquals(-1, layout.at(66, 43));
        assertEquals(6, layout.at(67, 43));
        assertEquals(2, layout.at(60, 85));
        assertEquals(-1, layout.at(8, 80));
    }
}
