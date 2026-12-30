package com.cybersicilian.exile_commons.economy;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TradePricesTest {
    private static Commodity item(long base, int order) {
        return new Commodity("good", base, 0.025, false, Tier.HAMLET, CommodityKind.CRAFTED, 0, List.of(), order, 0);
    }

    @Test void aSaleAndItsReverseShareOneInventoryBoundary() {
        for (long base : List.of(1L, 2L, 9L, 25L, 99L, 101L, 132L, 9999L, 10001L)) {
            for (int depth : List.of(0, 2, 16, 64)) {
                var c = item(base, depth);
                for (double ring : List.of(0.6, 1.0, 1.55)) {
                    for (double stock : List.of(1.0, 1.75, 5.0, 16.25, 170.0)) {
                        for (double target : List.of(0.0, 0.125, 4.0, 33.5, 216.0)) {
                            var m = new Market(100_000_000);
                            m.setRingFactor(ring);
                            m.setStock("good", stock);
                            // Combine Exact Change with the largest discount, buy one then offer it anywhere in town.
                            var purchase = m.buyFromTown(c, 1, target, 0.2, 100_000_000, true);
                            assertEquals(1, purchase.units());
                            assertTrue(purchase.coins() >= TradePrices.traveller(c, ring));
                            var resale = m.sellToTown(c, 1, target, 0.2, true);
                            assertTrue(resale.coins() <= purchase.coins(), "stock " + stock + " target " + target);
                            if (resale.units() == 1) assertEquals(stock, m.stock("good"));
                        }
                    }
                }
            }
        }
    }

    @Test void buyingAHaggledLotAndSplittingItAcrossSalesDoesNotPay() {
        for (int base : List.of(1, 3, 7, 28, 97, 101, 130, 9999, 10001)) {
            for (int size : List.of(1, 3, 8, 64)) {
                for (int order : List.of(0, 8, 32)) {
                    var m = new Market(100_000_000);
                    var c = item(base, order);
                    double target = 18;
                    m.setStock(c.id(), 20.75);
                    var ask = ShopLots.sells(m, c, target, size, .5, 0, true).orElseThrow();
                    var deal = ShopLots.off(ask, 75);
                    assertTrue(TradePrices.covers(m, c, target, deal));
                    ShopLots.apply(m, deal);
                    var resale = m.sellToTown(c, deal.units(), target, .25, true);
                    assertEquals(deal.units(), resale.units());
                    assertTrue(resale.coins() <= deal.copper());
                    var bid = ShopLots.buys(m, c, target, size, true).orElseThrow();
                    assertTrue(TradePrices.covers(m, c, target, bid));
                    ShopLots.apply(m, bid);
                    var rebuy = m.buyFromTown(c, bid.units(), target, .25, 100_000_000, true);
                    assertEquals(bid.units(), rebuy.units());
                    assertTrue(rebuy.coins() >= bid.copper());
                    assertEquals(20.75, m.stock(c.id()));
                }
            }
        }
    }

    @Test void coinAndHoardRoundingStayUnderTheReturnValue() {
        for (long cap : List.of(1L, 99L, 100L, 101L, 120L, 160L, 299L, 9999L, 10001L, 15555L, 999999L)) {
            for (boolean exact : List.of(true, false)) {
                long payout = ShopLots.boundedPayout(cap * 2, cap, exact);
                assertTrue(payout > 0 && payout <= cap, "payout " + payout);
                assertEquals(payout, ShopLots.payout(payout, false).value());
            }
        }
        var imported = ShopLots.atLeast(new ShopLots.Lot(ShopLots.Side.SELLS, "glass", 4, 315, 1), 271);
        assertEquals(271, ShopLots.off(imported, 80).copper());
    }

    @Test void aFullOrderOrSpentTreasuryLeavesExcessGoodsInPlayersHands() {
        var c = item(19, 8);
        var m = new Market(1000);
        assertEquals(0, TradePrices.traveller(c, 1));
        m.setStock(c.id(), 5.5);
        var sold = m.sellToTown(c, 64, .5, 1);
        assertEquals(2, sold.units());
        assertEquals(7.5, m.stock(c.id()));
        assertEquals(0, m.sellToTown(c, 64, .5, 1).units());
        assertEquals(1000 - sold.coins(), m.treasury());
        var poor = new Market(1);
        assertEquals(0, poor.sellToTown(c, 64, .5, 1).units());
        assertEquals(1, poor.treasury());
    }

    @Test void aHeldOfferCannotMintStockOrCrossTheNewPrice() {
        var m = new Market(100_000);
        var c = item(60, 8);
        m.setStock(c.id(), 24);
        var cheap = ShopLots.sells(m, c, 12, 1).orElseThrow();
        m.setStock(c.id(), 1);
        assertFalse(TradePrices.covers(m, c, 12, cheap));
        // Below one silver the single-coin stack preserves the actual shortage premium.
        var high = ShopLots.buys(m, c, 12, 1).orElseThrow();
        assertTrue(high.copper() > TradePrices.boundary(m, c, 13, 12));
        m.setStock(c.id(), 12);
        assertFalse(TradePrices.covers(m, c, 12, high));
        m.setStock(c.id(), 30);
        assertFalse(TradePrices.covers(m, c, 12, high));
    }

    @Test void importedBundlesCannotBeHaggledBelowTheLocalBidOrSplitForProfit() {
        for (int size : List.of(1, 2, 4, 8, 16, 64)) {
            for (int order : List.of(0, 4, 64)) {
                for (long base : List.of(1L, 3L, 15L, 40L, 110L, 1001L)) {
                    var c = item(base, order);
                    var m = new Market(100_000_000);
                    m.setRingFactor(1.55);
                    m.setStock("good", 1.25);
                    long floor = TradePrices.bundle(m, c, 80, size, false);
                    long paid = ShopLots.charge(ShopLots.off(2, 90), floor, true);
                    assertTrue(paid >= floor);
                    assertTrue(paid >= TradePrices.bundle(m, c, 80, size, true));
                    assertEquals(paid, ShopLots.value(ShopLots.cost(paid)));
                    assertTrue(paid >= size * TradePrices.traveller(c, m.level()));
                    long received = 0;
                    for (int i = 0; i < size; i++)
                        received += m.sellToTown(c, 1, 80, 0.1, true).coins();
                    assertTrue(paid >= received);
                    long bid = TradePrices.bundle(m, c, 80, size, true);
                    assertTrue(bid <= size * TradePrices.ask(m, c, m.stock("good"), 80, 0.1, true));
                }
            }
        }
    }
}
