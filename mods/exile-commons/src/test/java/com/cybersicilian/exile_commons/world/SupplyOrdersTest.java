package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.work.SupplyCause;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityKind;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.town.ChainReadout.Row;
import com.cybersicilian.exile_commons.town.Settlement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupplyOrdersTest {
    @Test void scrollQuotesTheNextSaleAndAccountsForFractionalStockAndUnpaidItems() {
        var s = new Settlement(new UUID(1, 2), "Forge", 5000);
        var c = new Commodity("sheet", 80, 0, false, Tier.HAMLET, CommodityKind.CRAFTED, 0, List.of(), 4, 0);
        var order = new Row("sheet", 0, 0, .5, 0, "", SupplyCause.NONE, "", 30, 0, 0, -1);
        s.market.setStock(c.id(), .5);
        assertEquals(3, SupplyOrders.demand(s, order, c, 64, 0));
        assertEquals(1, SupplyOrders.demand(s, order, c, 64, 2));
        assertEquals(0, SupplyOrders.demand(s, order, c, 64, 4));
        assertEquals(1, SupplyOrders.demand(s, order, c, 1, 0));
        assertEquals(5000, s.market.treasury());
        for (int i = 0; i < 3; i++) {
            long quote = TradePostBlockEntity.bid(s, c);
            assertTrue(quote > 0);
            var sale = s.market.sellToTown(c, 1, s.target(c), 1);
            assertEquals(1, sale.units());
            assertEquals(quote, sale.coins());
        }
        long left = s.market.treasury();
        assertEquals(0, TradePostBlockEntity.bid(s, c));
        assertEquals(0, SupplyOrders.demand(s, order, c, 64, 0));
        assertEquals(0, s.market.sellToTown(c, 1, s.target(c), 1).units());
        assertEquals(left, s.market.treasury());
    }
}
