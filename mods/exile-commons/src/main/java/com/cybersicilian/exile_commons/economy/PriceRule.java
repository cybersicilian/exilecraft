package com.cybersicilian.exile_commons.economy;

import com.cybersicilian.exile.rules.economy.PriceCurve;

/**
 * Price follows stock: price = base x clamp((target / stock)^0.6, 0.25, 4). The curve itself is the pure rules'
 * {@link PriceCurve}, shared with the off-screen economy (docs/economy.md).
 */
public final class PriceRule {
    public static final double EXPONENT = PriceCurve.EXPONENT;
    public static final double FLOOR = PriceCurve.FLOOR;
    public static final double CEILING = PriceCurve.CEILING;
    /** Target stock is this many days of use. */
    public static final double TARGET_DAYS = PriceCurve.TARGET_DAYS;

    private PriceRule() {
    }

    /** Multiplier on base value for a stock level. */
    public static double multiplier(double stock, double target) {
        return PriceCurve.multiplier(stock, target);
    }

    /** Unit price in copper, never below 1. */
    public static long unitPrice(long base, double stock, double target) {
        return Math.max(1L, Math.round(base * multiplier(stock, target)));
    }
}
