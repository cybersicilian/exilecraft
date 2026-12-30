package com.cybersicilian.exile_commons.economy;

/**
 * Quotes at the boundary between two adjacent inventories. Buying the last piece of a stack
 * and returning it must use the same stock point, including when the books hold a fraction.
 * Transport, production and changes in demand can move that boundary. Discounts, skills,
 * the traveller's standing offer and coin denominations cannot cross it.
 */
public final class TradePrices {
    public static final double TRAVELLER = 0.6;
    private static final double WHOLESALE = 0.875;
    private static final double LIMIT = 0.90;

    private TradePrices() {}

    public static long traveller(Commodity c, double level) {
        return c.localOrder() ? 0 : Math.max(1, Math.round(c.baseValue() * TRAVELLER * level));
    }

    static long at(Market market, Commodity c, double stock, double target) {
        // A shop quotes small orders against one batch of working stock. This avoids a fourfold
        // price jump for the only sheet or axle on a shelf with fractional daily consumption.
        return PriceLevel.apply(PriceRule.unitPrice(c.baseValue(), stock + c.orderSize(), target + c.orderSize()), market.level());
    }

    // An ask takes the piece at stock S. The matching bid would put the piece back at S.
    static long boundary(Market m, Commodity c, double stock, double target) {
        return Math.max(1L, Math.round(at(m, c, stock, target) * LIMIT));
    }

    static long floor(Market m, Commodity c, double stock, double target) {
        return Math.max(traveller(c, m.level()), boundary(m, c, stock, target));
    }

    public static long ask(Market m, Commodity c, double stock, double target, double factor, boolean exact) {
        return Math.max(floor(m, c, stock, target), Market.charged(at(m, c, stock, target) * factor, exact));
    }

    public static long bid(Market m, Commodity c, double stock, double target, double factor, boolean exact) {
        if (c.localOrder() && remaining(c, stock, target) < 1) return 0;
        long cap = boundary(m, c, stock + 1, target);
        return Math.min(cap, Market.paid(at(m, c, stock + 1, target) * WHOLESALE / Math.max(.01, factor), exact));
    }

    /**
     * The specialist's separate stock does not change the store's inventory. An imported piece can be
     * resold at S+1. A specialist bid also competes with imports from another counter.
     * Use the first unit's bound throughout the bundle so splitting, discounts and partial resale cannot help.
     */
    public static long bundle(Market m, Commodity c, double target, int units, boolean bought) {
        double stock = m.stock(c.id());
        long perUnit = bought ? boundary(m, c, stock + 1, target) : floor(m, c, stock + 1, target);
        return units * perUnit;
    }

    /** A professional order can absorb at least one batch. No stock or coins are created here. */
    public static int remaining(Commodity c, double stock, double target) {
        double wanted = Math.max(c.orderSize(), ShopLots.WANT * target);
        return (int) Math.max(0, Math.floor(wanted - stock));
    }

    /** Recheck a held quote even if another counter, sale or dawn has changed the town's books. */
    public static boolean covers(Market m, Commodity c, double target, ShopLots.Lot lot) {
        return covers(m, c, target, lot, m.stock(c.id()));
    }

    /** Price news and a bulk purchase must promise no more than can clear at this price. */
    public static int uses(Market m, Commodity c, double target, ShopLots.Lot lot) {
        boolean sale = lot.side() == ShopLots.Side.SELLS;
        int low = 0, high = lot.uses();
        if (!sale) high = (int) Math.min(high, m.treasury() / lot.copper());
        while (low < high) {
            int test = (low + high + 1) / 2;
            double at = m.stock(c.id()) + (sale ? -1 : 1) * (test - 1) * lot.units();
            if (covers(m, c, target, lot, at)) low = test;
            else high = test - 1;
        }
        return low;
    }

    private static boolean covers(Market m, Commodity c, double target, ShopLots.Lot lot, double stock) {
        boolean asks = lot.side() == ShopLots.Side.SELLS;
        if (asks ? stock < lot.units() : remaining(c, stock, target) < lot.units()) return false;
        long bound = 0;
        for (int i = 0; i < lot.units(); i++)
            bound += asks ? floor(m, c, stock - i, target) : boundary(m, c, stock + i + 1, target);
        return asks ? lot.copper() >= bound : lot.copper() <= bound;
    }
}
