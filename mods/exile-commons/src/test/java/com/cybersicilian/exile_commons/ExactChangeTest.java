package com.cybersicilian.exile_commons;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Market;
import com.cybersicilian.exile_commons.economy.ShopLots;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Precision's Exact Change (#2141): a merchant's price never rounds in the merchant's favour. */
class ExactChangeTest {
    @Test
    void aUnitRoundsTheCustomersWay() {
        assertEquals(3, Market.charged(2.6, false));
        assertEquals(2, Market.charged(2.6, true), "charged: rounded down");
        assertEquals(2, Market.paid(2.4, false));
        assertEquals(3, Market.paid(2.4, true), "paid: rounded up");
        assertEquals(1, Market.charged(0.3, true), "never under one copper");
    }

    @Test
    void coinsRoundTheCustomersWay() {
        // 10,051 copper: a sapphire and 51 garnets, which two stacks can't hold, so the topaz rounds
        List<ShopLots.Coin> usual = ShopLots.cost(10_051), exact = ShopLots.cost(10_051, true);
        assertEquals(10_100, value(usual));
        assertEquals(10_000, value(exact));
        assertEquals(1, ShopLots.payout(10_050).count());
        assertEquals(Coins.Kind.SAPPHIRE, ShopLots.payout(10_050, true).kind());
        assertEquals(2, ShopLots.payout(10_050, true).count());
    }

    private static long value(List<ShopLots.Coin> coins) {
        long v = 0;
        for (ShopLots.Coin c : coins) v += c.kind().value * c.count();
        return v;
    }
}
