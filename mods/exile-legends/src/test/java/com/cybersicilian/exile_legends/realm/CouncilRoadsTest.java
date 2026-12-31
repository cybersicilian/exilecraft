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
    @Test void openingAReserveDoesNotGuaranteeItsDelivery() {
        var plan = com.cybersicilian.exile_commons.town.ExportPlan.release("ingots",16,3.94,2,2,0.70).orElseThrow();
        String effect = CouncilRoads.release("Alderwick","Millford",0.70,"Open",plan,"Quote pending.");
        assertTrue(effect.contains("Keep 16 → 2 on all roads"));
        assertTrue(effect.contains("Millford needs 0.7 Ingots"));
        assertTrue(effect.contains("Other buyers"));
        assertTrue(effect.contains("Opens 1 more"));
        assertFalse(effect.contains("received"));
        assertTrue(effect.endsWith("Quote pending."));
    }

    @Test void liveShortfallNeedsBothChartersAndOneCommodity() {
        var goods = com.cybersicilian.exile_commons.economy.CommodityRegistry.defaults();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var buyer = new Stall(b, new Market(29), g -> 1.16);
        var load = new TownTrade.Shipment(a,b,"ingots",1,0.85,29,0,0);
        var timber = new TownTrade.Shipment(a,b,"timber",1,0.85,28,0,0);
        var last = java.util.List.of(load);
        buyer.market().setStock("ingots",0.30+0.85);
        assertEquals("",CouncilRoads.balance(last,false,"Millford",buyer,goods));
        assertEquals("",CouncilRoads.balance(java.util.List.of(),true,"Millford",buyer,goods));
        assertEquals("",CouncilRoads.balance(java.util.List.of(load,timber),true,"Millford",buyer,goods));
        assertEquals("",CouncilRoads.balance(last,true,"Millford",new Stall(a,new Market(29),g->1),goods));
        assertTrue(CouncilRoads.balance(last,true,"Millford",buyer,goods).contains("1.15 of 1.16 · 0.01 short"));
        buyer.market().setStock("ingots",1.159);
        assertTrue(CouncilRoads.balance(last,true,"Millford",buyer,goods).contains("<0.01 short"));
        buyer.market().setStock("ingots",1.16);
        assertTrue(CouncilRoads.balance(last,true,"Millford",buyer,goods).contains("Target met"));
        assertEquals(1.16,buyer.market().stock("ingots"));
        assertEquals(29,buyer.market().treasury());
    }

    @Test void deliveryShowsTheActualAmountAfterLoss() {
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var load = new TownTrade.Shipment(a, b, "ingots", 1, 0.85, 29, 0, 0);
        var one = CouncilRoads.receipt(java.util.List.of(load));
        assertTrue(one.contains("Ingots"));
        assertTrue(one.contains("1 sent → 0.85 received"));
        var another = new TownTrade.Shipment(a, b, "timber", 1, 0.85, 28, 0, 0);
        var both = CouncilRoads.receipt(java.util.List.of(load, another));
        assertTrue(both.contains("Mixed Cargo"));
        assertTrue(both.contains("2 sent → 1.7 received"));
        assertTrue(CouncilRoads.receipt(java.util.List.of()).startsWith("Nothing sent"));
        assertEquals("1.15", CouncilFolio.amount(0.3 + 0.85));
        assertEquals("≈0.86", CouncilFolio.amount(0.855));
        assertEquals("2.94", CouncilFolio.amount(3.94 - 1));
    }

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
