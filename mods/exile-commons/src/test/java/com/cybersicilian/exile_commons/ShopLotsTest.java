package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.ShopLots;
import com.cybersicilian.exile_commons.economy.Tier;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A townsperson's shop: lots, their coin prices, and the market moving by exactly each lot. */
class ShopLotsTest {
    private static final Commodity GRAIN = new Commodity("grain", 2, 0.5, true, Tier.HAMLET);
    private static final Commodity FLASKS = new Commodity("flasks", 200, 0.1, false, Tier.TOWN);

    @Test
    void cheapGoodsSellInLotsWorthAboutThirtyTwoCopper() {
        Market m = new Market(0);
        m.setStock("grain", 40);
        ShopLots.Lot lot = ShopLots.sells(m, GRAIN, 40, 64).orElseThrow();
        assertEquals(16, lot.units()); // 2c each at target stock
        assertTrue(lot.copper() >= 32 && lot.copper() < 64, "lot price " + lot.copper());
        assertEquals(2, lot.uses()); // 40 in stock: two whole lots of 16
    }

    @Test
    void aMarkupRaisesThePriceButNotTheLot() {
        Market m = new Market(0);
        m.setStock("grain", 40);
        ShopLots.Lot clean = ShopLots.sells(m, GRAIN, 40, 64).orElseThrow();
        ShopLots.Lot grimy = ShopLots.sells(m, GRAIN, 40, 64, 1.2).orElseThrow();
        assertEquals(clean.units(), grimy.units());
        assertEquals(clean.uses(), grimy.uses());
        assertTrue(grimy.copper() >= Math.round(clean.copper() * 1.2) - 1, clean.copper() + " -> " + grimy.copper());
    }

    @Test
    void noLotWithoutWholeUnitsInStock() {
        Market m = new Market(0);
        m.setStock("grain", 0.5);
        assertTrue(ShopLots.sells(m, GRAIN, 40, 64).isEmpty());
    }

    @Test
    void theTownBuysOnlyWhatItWantsAndCanPay() {
        Market m = new Market(1_000);
        m.setStock("grain", 70);
        ShopLots.Lot lot = ShopLots.buys(m, GRAIN, 40, 64).orElseThrow();
        assertEquals(10, lot.units()); // wants 80 - 70 = 10 more
        assertEquals(1, lot.uses());
        m.setStock("grain", 80);
        assertTrue(ShopLots.buys(m, GRAIN, 40, 64).isEmpty(), "full at twice its target");
        Market broke = new Market(0);
        assertTrue(ShopLots.buys(broke, GRAIN, 40, 64).isEmpty(), "an empty treasury buys nothing");
    }

    @Test
    void aLotMovesStockAndTreasuryByExactlyItsPrice() {
        Market m = new Market(500);
        m.setStock("grain", 40);
        ShopLots.Lot sold = ShopLots.sells(m, GRAIN, 40, 64).orElseThrow();
        ShopLots.apply(m, sold);
        assertEquals(40 - sold.units(), m.stock("grain"));
        assertEquals(500 + sold.copper(), m.treasury());
        ShopLots.Lot bought = ShopLots.buys(m, GRAIN, 40, 64).orElseThrow();
        ShopLots.apply(m, bought);
        assertEquals(40 - sold.units() + bought.units(), m.stock("grain"));
        assertEquals(500 + sold.copper() - bought.copper(), m.treasury());
    }

    @Test
    void dearGoodsComeInLotsWorthAboutTenSilver() {
        Market m = new Market(0);
        m.setStock("flasks", 20);
        ShopLots.Lot lot = ShopLots.sells(m, FLASKS, 20, 64).orElseThrow();
        assertEquals(5, lot.units()); // 2s each: five make about ten silver
        assertTrue(lot.copper() > 1_000 && lot.copper() < 1_200, "lot price " + lot.copper());
    }

    @Test
    void costsUseTheTwoLargestCoinsRoundedUp() {
        assertEquals(List.of(new ShopLots.Coin(Coins.Kind.GARNET, 37)), ShopLots.cost(37));
        assertEquals(List.of(new ShopLots.Coin(Coins.Kind.TOPAZ, 12), new ShopLots.Coin(Coins.Kind.GARNET, 34)),
                ShopLots.cost(1234));
        // 1g 2s 5c: gold and silver, the five copper rounded up to a third silver.
        assertEquals(List.of(new ShopLots.Coin(Coins.Kind.SAPPHIRE, 1), new ShopLots.Coin(Coins.Kind.TOPAZ, 3)),
                ShopLots.cost(Coins.SAPPHIRE + 205));
        assertEquals(List.of(new ShopLots.Coin(Coins.Kind.TOPAZ, 1)), ShopLots.cost(100));
    }

    @Test
    void payoutsAreOneStackToTheNearestCoin() {
        assertEquals(new ShopLots.Coin(Coins.Kind.GARNET, 100), ShopLots.payout(100));
        assertEquals(new ShopLots.Coin(Coins.Kind.TOPAZ, 10), ShopLots.payout(1_040));
        assertEquals(new ShopLots.Coin(Coins.Kind.TOPAZ, 11), ShopLots.payout(1_060));
        assertEquals(new ShopLots.Coin(Coins.Kind.GARNET, 1), ShopLots.payout(0));
    }
}
