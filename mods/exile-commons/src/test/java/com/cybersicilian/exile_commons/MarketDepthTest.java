package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.TradePrices;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Book;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth.Lot;
import com.cybersicilian.exile_commons.town.TownGround;
import org.junit.jupiter.api.Test;

class MarketDepthTest {
    @Test void reachFollowsTradeAndIncludesTheBoundary() {
        assertEquals(512, MarketDepth.radius(0));
        assertEquals(1280, MarketDepth.radius(50));
        assertEquals(2048, MarketDepth.radius(100));
        for (int level = 1; level <= 99; level++) {
            int r = MarketDepth.radius(level);
            assertTrue(TownGround.inColumn(-100, 50, r - 100, 50, r));
            assertFalse(TownGround.inColumn(-100, 50, r - 100, 51, r));
            if (level < 99) assertTrue(MarketDepth.radius(level + 1) > r);
        }
    }

    @Test void pickTheBestUnitPriceOnEachSideWithoutAddingSharedStock() {
        var two = new Lot(2, 12, 5);
        var five = new Lot(5, 25, 1);
        var book = Book.EMPTY.with(true, two).with(true, five).with(false, two).with(false, five);
        assertEquals(five, book.buy());
        assertEquals(two, book.sell());
        var deeper = new Lot(3, 15, 4);
        assertEquals(12, book.with(true, deeper).with(true, deeper).buy().volume());
        assertNull(Book.EMPTY.with(false, two).buy());
        assertNull(Book.EMPTY.with(true, two).sell());
    }

    @Test void counterDoesNotOfferTheTravellersFallbackAsTownDemand() {
        var c = new Commodity("grain", 8, 1, true, Tier.HAMLET);
        var market = new Market(0);
        assertEquals(Book.EMPTY, MarketDepth.counter(Book.EMPTY, market, c, 20, 1, 64));
        market.addTreasury(10000);
        assertEquals(Book.EMPTY, MarketDepth.counter(Book.EMPTY, market, c, 20, market.price(c, 20) + 1, 64));
    }

    @Test void counterMatchesActualSaleUpToFirstPriceChangeWithoutTouchingTheBooks() {
        var c = new Commodity("grain", 8, 1, true, Tier.HAMLET);
        for (int stock = 0; stock < 100; stock++) {
            for (long funds : new long[]{1, 24, 5000}) {
                var market = new Market(funds);
                market.setStock("grain", stock);
                market.setRingFactor(1.5);
                long price = TradePrices.bid(market, c, stock, 20, 1, false);
                var bid = MarketDepth.counter(Book.EMPTY, market, c, 20, 1, 64).sell();
                assertEquals(funds, market.treasury());
                assertEquals(stock, market.stock(c.id()));
                int units = 0;
                while (units < 64 && TradePrices.bid(market, c, market.stock(c.id()), 20, 1, false) == price
                        && market.sellToTown(c, 1, 20, 1).units() == 1)
                    units++;
                assertEquals(units == 0 ? null : new Lot(1, price, units), bid);
            }
        }
    }
}
