package com.cybersicilian.exile_commons.economy;

import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

/** Interleave counter purchases and held villager offers without production, travel or a restock. */
final class MarketSequence {
    private static final double[] TARGETS = {0, 0.125, 12.75, 90};
    private static final double[] RINGS = {0.6, 1, 1.55};
    private static final double[] FACTORS = {0.08, 0.5, 1, 1.5};
    private static final int[] STACKS = {1, 16, 64};
    private static final long OPENING = 1_000_000;
    private final Commodity good;
    private final Random rng;
    private int trades, refused, partial;

    MarketSequence(Commodity good) {
        this.good = good;
        // A new good or a reordered catalogue must not change another item's test.
        rng = new Random(38273830L ^ good.id().hashCode());
    }

    void check() {
        for (int stack : STACKS)
            for (double ring : RINGS)
                for (double target : TARGETS)
                    simulate(stack, ring, target);
        assertTrue(trades > 0, good.id() + " never traded");
    }

    int staleOffers() { return refused; }
    int partFilled() { return partial; }

    private void simulate(int stack, double ring, double target) {
        double opening = 1 + rng.nextInt(99) + rng.nextInt(4) * 0.25;
        var market = new Market(OPENING);
        market.setStock(good.id(), opening);
        market.setRingFactor(ring);
        int held = 0;
        long coins = 0;
        ShopLots.Lot ask = null, bid = null;
        for (int step = 0; step < 48; step++) {
            boolean buy = held == 0 || rng.nextBoolean();
            boolean exact = rng.nextBoolean();
            double factor = FACTORS[rng.nextInt(FACTORS.length)];
            int units;
            long value;
            if (rng.nextBoolean()) {
                int want = 1 + rng.nextInt(buy ? stack : Math.min(stack, held));
                var quote = buy ? market.quotePurchase(good, want, target, factor, exact, OPENING, 0)
                                : market.quoteSale(good, want, target, factor, exact, 0);
                var trade = buy ? market.buyFromTown(good, want, target, factor, OPENING, exact)
                                : market.sellToTown(good, want, target, factor, exact);
                units = trade.units();
                value = trade.coins();
                assertEquals(quote.units(), units, good.id());
                assertEquals(quote.coins(), value, good.id());
                if (units > 0 && units < want) partial++;
            } else {
                if (rng.nextInt(3) != 0) {
                    if (buy) ask = ShopLots.sells(market, good, target, stack, factor, 0, exact)
                            .map(lot -> ShopLots.off(lot, rng.nextInt(90))).orElse(null);
                    else bid = ShopLots.buys(market, good, target, stack, exact).orElse(null);
                }
                var lot = buy ? ask : bid;
                if (lot == null || (!buy && lot.units() > held)) continue;
                if (!TradePrices.covers(market, good, target, lot)) {
                    refused++;
                    continue;
                }
                assertTrue(TradePrices.uses(market, good, target, lot) > 0, good.id());
                ShopLots.apply(market, lot);
                units = lot.units();
                value = lot.copper();
            }
            if (units > 0) trades++;
            held += buy ? units : -units;
            coins += buy ? -value : value;
            assertEquals(opening, market.stock(good.id()) + held, good.id());
            assertEquals(OPENING, market.treasury() + coins, good.id());
            if (held < 0 || coins > 0) fail(good.id() + " stack " + stack + ", ring " + ring
                    + ", target " + target + ", step " + step + " left " + held + " units and " + coins + " copper");
        }
    }
}
