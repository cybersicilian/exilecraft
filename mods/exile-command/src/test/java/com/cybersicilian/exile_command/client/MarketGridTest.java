package com.cybersicilian.exile_command.client;

import static com.cybersicilian.exile_command.client.MarketGrid.Action.*;
import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_command.net.TradeNetwork;
import com.cybersicilian.exile_command.net.TradeNetwork.Row;
import org.junit.jupiter.api.Test;

class MarketGridTest {
    @Test void keepAndCoverNeverOverlapNamesStockOrFlows() {
        for (int w = 298; w <= 458; w++) {
            var grid = new MarketGrid(w);
            assertTrue(grid.nameEnd() >= 82);
            assertTrue(grid.next() + 88 <= w);
            assertTrue(grid.flow() + 58 <= w);
            for (int x = -2; x < w + 2; x++) {
                boolean keep = x >= grid.keep() && x < grid.cover();
                assertEquals(keep, grid.action(x, 0) == RAISE);
                assertEquals(keep, grid.action(x, 1) == LOWER);
                assertEquals(x >= grid.cover() && x < grid.flow(), grid.action(x, 0) == COVER);
                assertEquals(x >= 0 && x < grid.nameEnd(), grid.action(x, 0) == NAME);
                assertEquals(DETAILS, grid.action(x, 2));
            }
        }
    }

    private static Row row(int target, int keep, int cover) {
        return new Row("ingots", "", 4, target, keep, 0, 1, cover, 0, 0);
    }

    @Test void anOrderRequiresAnAcknowledgedAndAuthorizedRow() {
        for (var action : MarketGrid.Action.values()) {
            var r = row(2, 3, 5);
            assertTrue(TradeReserve.proposal(r, action, true, false, false).isEmpty());
            assertTrue(TradeReserve.proposal(r, action, true, true, true).isEmpty());
        }
        assertTrue(TradeReserve.proposal(row(2, 0, 8), NAME, false, true, false).isEmpty());
        assertTrue(TradeReserve.proposal(row(2, 0, 8), DETAILS, false, true, false).isEmpty());
    }

    @Test void coverOnlyRaisesTheFloorAndCarriesTheDisplayedBeforeValue() {
        for (int t = 0; t < 8; t++) for (int k = 0; k <= 16; k++) for (int shift = 0; shift < 12; shift++) {
            var order = TradeReserve.proposal(row(t, k, shift), COVER, false, true, false);
            assertEquals(shift > Math.max(t, k), order.isPresent());
            if (order.isPresent()) assertEquals(new TradeNetwork.Order("ingots", shift, k), order.get());
        }
    }

    @Test void signedHoldsAndShiftShortcutsRemainAvailable() {
        var r = row(2, 0, 2);
        assertEquals(16, TradeReserve.proposal(r, RAISE, false, true, false).orElseThrow().keep());
        assertEquals(TradeNetwork.KEEP_ALL, TradeReserve.proposal(r, RAISE, true, true, false).orElseThrow().keep());
        assertEquals(0, TradeReserve.proposal(row(2, 80, 2), LOWER, true, true, false).orElseThrow().keep());
        assertEquals(64, TradeReserve.proposal(row(2, 80, 2), LOWER, false, true, false).orElseThrow().keep());
        assertTrue(TradeReserve.proposal(r, LOWER, false, true, false).isEmpty());
        assertTrue(TradeReserve.proposal(row(2, TradeNetwork.KEEP_ALL, 2), RAISE, true, true, false).isEmpty());
        assertEquals("– / ≈1", TradeTable.flow(r));
    }
}
