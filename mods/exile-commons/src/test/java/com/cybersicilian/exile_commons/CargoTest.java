package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.TradePrices;
import com.cybersicilian.exile_commons.economy.Market.Limit;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Fill;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Lot;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CargoTest {
    private static final Commodity GOOD = new Commodity("grain", 48, 1, true, Tier.HAMLET);

    @BeforeEach void prices() { Market.setPriceLevel(1); }

    @Test void aVisitLocksThePriceWhileOtherKeepersShareItsStock() {
        Market market = new Market(2000);
        market.setStock("grain", 39);
        var c = new Commodity("grain", 5, 1, true, Tier.HAMLET);
        var lot = ShopLots.sells(market, c, 30, 64, 1, 8).orElseThrow();
        var offer = new Lot(lot.units(), lot.copper(), lot.uses());
        var first = Fill.best(null, offer, true, 64, 5000);
        var both = Fill.best(first, offer, true, 64, 5000);
        assertEquals(first, both);
        assertEquals(Limit.OFFER, both.quote().limit());
        assertTrue(lot.uses() > 1);
        for (int i = 0; i < lot.uses(); i++) ShopLots.apply(market, lot);
        assertEquals(39 - both.quote().units(), market.stock("grain"));
        assertEquals(2000 + both.quote().coins(), market.treasury());
        assertTrue(market.stock("grain") >= 8);
    }

    @Test void chooseOneKeeperForTheCargoAndLeaveOddUnitsAlone() {
        var cheap = Fill.best(null, new Lot(3, 3, 1), true, 11, 40);
        var deep = Fill.best(cheap, new Lot(5, 9, 3), true, 11, 40);
        assertEquals(10, deep.quote().units());
        assertEquals(18, deep.quote().coins());
        assertEquals(Limit.WHOLE_LOT, deep.quote().limit());
        assertEquals(16, Fill.best(deep, new Lot(5, 8, 3), true, 11, 40).quote().coins());
        assertEquals(20, Fill.best(deep, new Lot(5, 10, 3), false, 11, 40).quote().coins());
        assertEquals(Limit.PURSE, Fill.best(null, new Lot(5, 10, 3), true, 11, 9).quote().limit());
        assertEquals(Limit.TREASURY, Fill.best(null, new Lot(5, 10, 3), false, 11, 12).quote().limit());
    }

    @Test void everyMarginalPriceMatchesSuccessiveSingleTrades() {
        for (boolean exact : new boolean[]{false, true}) for (boolean buying : new boolean[]{false, true}) {
            for (double factor : new double[]{0.78, 1, 1.23}) {
                Market market = new Market(50000);
                market.setRingFactor(1.17);
                market.setStock("grain", 36.5);
                var q = buying ? market.quotePurchase(GOOD, 31, 20, factor, exact, 50000, 0)
                        : market.quoteSale(GOOD, 31, 20, factor, exact, 0);
                assertEquals(36.5, market.stock("grain"));
                assertEquals(50000, market.treasury());
                assertEquals(Limit.FILLED, q.limit());
                assertEquals(31, q.units());
                assertTrue(buying ? q.last() > q.first() : q.last() < q.first());
                long total = 0;
                for (int i = 0; i < q.units(); i++) {
                    double held = market.stock(GOOD.id());
                    long expected = buying ? TradePrices.ask(market, GOOD, held, 20, factor, exact)
                            : TradePrices.bid(market, GOOD, held, 20, factor, exact);
                    if (i == 0) assertEquals(q.first(), expected);
                    if (i == q.units() - 1) assertEquals(q.last(), expected);
                    var trade = buying ? market.buyFromTown(GOOD, 1, 20, factor, 50000, exact)
                            : market.sellToTown(GOOD, 1, 20, factor, exact);
                    assertEquals(expected, trade.coins());
                    total += expected;
                }
                assertEquals(total, q.coins());
                assertEquals(50000 + (buying ? total : -total), market.treasury());
            }
        }
    }

    @Test void reserveAndPurseBoundActualWithdrawalAndRepeats() {
        Market m = new Market(0);
        m.setStock("grain", 14.5);
        long budget = m.quotePurchase(GOOD, 3, 20, 1, true, 10000, 5.5).coins();
        var partial = m.quotePurchase(GOOD, 64, 20, 1, true, budget, 5.5);
        assertEquals(Limit.PURSE, partial.limit());
        assertEquals(3, partial.units());
        assertEquals(partial.trade(), m.buyFromTown(GOOD, 64, 20, 1, budget, true, 5.5));
        var rest = m.quotePurchase(GOOD, 64, 20, 1, true, 10000, 5.5);
        assertEquals(Limit.RESERVE, rest.limit());
        assertEquals(rest.trade(), m.buyFromTown(GOOD, 64, 20, 1, 10000, true, 5.5));
        assertEquals(0, m.buyFromTown(GOOD, 64, 20, 1, 10000, true, 5.5).units());
        assertEquals(5.5, m.stock("grain"));
        assertEquals(rest.coins() + budget, m.treasury());
        assertEquals(Limit.STOCK, m.quotePurchase(GOOD, 64, 20, 1, false, 10000, 0).limit());
    }

    @Test void travellerAndTreasuryLimitTownDemand() {
        Market m = new Market(50000);
        var q = m.quoteSale(GOOD, 64, 20, 1, false, GOOD.baseValue());
        assertEquals(Limit.TRAVELLER, q.limit());
        assertTrue(q.last() >= GOOD.baseValue());
        assertEquals(q.trade(), m.sellToTown(GOOD, q.units(), 20, 1));
        assertTrue(TradePrices.bid(m, GOOD, m.stock(GOOD.id()), 20, 1, false) < GOOD.baseValue());
        Market poor = new Market(q.coins());
        var bid = poor.quoteSale(GOOD, 64, 20, 1, false, 0);
        assertEquals(Limit.TREASURY, bid.limit());
        assertEquals(bid.trade(), poor.sellToTown(GOOD, 64, 20, 1));
        assertEquals(0, poor.treasury());
        assertEquals(q.units(), poor.stock("grain"));
    }

    @Test void aFreightDeliveryRepricesBothEndsOfTheRoute() {
        var goods = CommodityRegistry.defaults();
        var c = goods.require("grain");
        var a = new TownTrade.Stall(UUID.randomUUID(), new Market(5000), g -> 20);
        var b = new TownTrade.Stall(UUID.randomUUID(), new Market(5000), g -> 20);
        var link = new Transport.Link(a.id(), b.id(), 300);
        link.built = Transport.Kind.ROAD;
        a.market().setStock(c.id(), 36);
        var before = a.market().quotePurchase(c, 16, 20, 1, false, 5000, 5);
        var bid = b.market().quoteSale(c, 16, 20, 1, false, 0);
        assertFalse(TownTrade.haul(link, a, b, goods, TownTrade.Terms.FREE).isEmpty());
        var after = a.market().quotePurchase(c, 16, 20, 1, false, 5000, 5);
        assertTrue(after.coins() > before.coins() || after.units() < before.units());
        assertTrue(b.market().quoteSale(c, 16, 20, 1, false, 0).coins() < bid.coins());
        assertEquals(10000, a.market().treasury() + b.market().treasury());
    }
}
