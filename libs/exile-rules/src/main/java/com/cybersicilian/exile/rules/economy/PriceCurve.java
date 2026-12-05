package com.cybersicilian.exile.rules.economy;

/**
 * Price follows stock (docs/economy.md § Prices): the multiplier on a good's base value is
 * {@code clamp((target / stock)^0.6, 0.25, 4)}, 1 when the stores hold exactly the target, 4 when they are empty, a
 * quarter in a glut, and a quarter when nobody wants the good at all (target 0). Commons' {@code PriceRule} and the
 * off-screen rules ({@code libs/exile-sim/rules/src/econ}) use this one curve; both test suites read the same fixture.
 */
public final class PriceCurve {
    public static final double EXPONENT = 0.6;
    public static final double FLOOR = 0.25;
    public static final double CEILING = 4.0;
    /** Target stock is this many days of the town's use. */
    public static final double TARGET_DAYS = 4.0;

    private PriceCurve() {
    }

    /** Multiplier on base value for a stock level. */
    public static double multiplier(double stock, double target) {
        if (target <= 0) return FLOOR; // nobody wants it here
        if (stock <= 0) return CEILING;
        return Math.max(FLOOR, Math.min(CEILING, Math.pow(target / stock, EXPONENT)));
    }

    /** Target stock for a day's use: {@link #TARGET_DAYS} of it. */
    public static double target(double perDay) {
        return Math.max(0, perDay) * TARGET_DAYS;
    }
}
