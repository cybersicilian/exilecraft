package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_commons.economy.Coffer;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityKind;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Stall;
import com.cybersicilian.exile_commons.economy.trade.TownTrade.Terms;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouncilRoadsTest {
    @Test void aPactCannotFixAnEmptyPurseOrARoadThatLosesTooMuch() {
        Commodity c = new Commodity("ingots", 100, 1, false, Tier.HAMLET, CommodityKind.CRAFTED);
        Stall seller = new Stall(UUID.randomUUID(), new Market(0), x -> 5);
        seller.market().setStock(c.id(), 100);
        Stall buyer = new Stall(UUID.randomUUID(), new Market(0), x -> 100);
        var toll = new Terms(10_000, new Coffer(0));
        var poor = TownTrade.quote(c, seller, buyer, 1, toll);
        assertEquals(TownTrade.Barrier.TOLL, poor.barrier());
        assertTrue(CouncilRoads.explain(c, poor, seller, buyer, 1).contains("both block"));
        var staple = new Commodity("grain", 4, 1, true, Tier.HAMLET, CommodityKind.STAPLE);
        seller.market().setStock(staple.id(), 100);
        var financed = TownTrade.quote(staple, seller, buyer, 1, toll);
        assertTrue(CouncilRoads.explain(staple, financed, seller, buyer, 1).contains("on credit"));
        buyer.market().addTreasury(100_000);
        var loss = TownTrade.quote(c, seller, buyer, 0, toll);
        assertTrue(CouncilRoads.explain(c, loss, seller, buyer, 0).contains("too little"));
        var viable = TownTrade.quote(c, seller, buyer, 1, toll);
        assertTrue(CouncilRoads.explain(c, viable, seller, buyer, 1).contains("At free passage"));
        assertEquals(100_000, buyer.market().treasury());
        assertEquals(100, seller.market().stock(c.id()));
    }
}
