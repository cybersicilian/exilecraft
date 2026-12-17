package com.cybersicilian.exile_commons.economy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShopRankTest {
    private static double after(int days, double earned) {
        double t = 0;
        for (int i = 0; i < days; i++) t = ShopRank.day(t, earned);
        return t;
    }

    @Test void aNewTraderStartsInTheCellar() {
        assertEquals(ShopRank.CELLAR, ShopRank.of(0, null, true));
    }

    @Test void aBetterTradeEndsWithABiggerShop() {
        assertEquals(ShopRank.STALL, ShopRank.of(after(60, 6), null, true), "a farmer's day of grain");
        assertEquals(ShopRank.SHOP, ShopRank.of(after(60, 43), null, true), "a cook's day of meals");
        assertEquals(ShopRank.EMPORIUM, ShopRank.of(after(60, 120), null, true), "a busy master's day");
    }

    @Test void anEmporiumNeedsAMarketBuilding() {
        assertEquals(ShopRank.SHOP, ShopRank.of(5000, ShopRank.SHOP, false));
        assertEquals(ShopRank.EMPORIUM, ShopRank.of(5000, ShopRank.SHOP, true));
    }

    @Test void aShopOutlastsAFewThinDays() {
        assertEquals(ShopRank.SHOP, ShopRank.of(200, ShopRank.SHOP, true));
        assertEquals(ShopRank.STALL, ShopRank.of(200, ShopRank.STALL, true));
        assertEquals(ShopRank.STALL, ShopRank.of(170, ShopRank.SHOP, true));
    }

    @Test void eachRankShowsMoreThanTheLast() {
        for (int i = 1; i < ShopRank.values().length; i++) {
            ShopRank a = ShopRank.values()[i - 1], b = ShopRank.values()[i];
            assertTrue(b.goods() > a.goods() && b.extras > a.extras && b.opens > a.opens, b + " over " + a);
        }
    }
}
