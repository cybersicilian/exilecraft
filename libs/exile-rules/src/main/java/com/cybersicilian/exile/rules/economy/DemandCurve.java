package com.cybersicilian.exile.rules.economy;

/**
 * How much of a good people take at a price (docs/economy.md § The demand curve). The price is given as its ratio to
 * the good's base value, the multiplier Commons' {@code PriceRule} puts on it from stock against target, so the server's
 * price level (which raises every price and every purse alike) moves nothing here.
 *
 * <p>{@code taken = perDay x clamp(ratio^-elasticity, 0, cap)}. A need barely bends (people go without other things
 * first) and never goes above its portion; a want halves when its price doubles and runs up to half again when the
 * good is cheap. The numbers are the same in the off-screen rules ({@code libs/exile-sim/rules/src/econ}), checked
 * against one fixture by both test suites.
 */
public final class DemandCurve {
    /** Elasticity of a need and of a want. */
    public static final double NEED_ELASTICITY = 0.15;
    public static final double WANT_ELASTICITY = 1.0;
    /** The most a cheap good is taken, as a share of the portion: a need never over, a want up to half again. */
    public static final double NEED_CAP = 1.0;
    public static final double WANT_CAP = 1.5;

    private DemandCurve() {
    }

    public static double elasticity(Appetite.Kind kind) {
        return kind == Appetite.Kind.NEED ? NEED_ELASTICITY : WANT_ELASTICITY;
    }

    public static double cap(Appetite.Kind kind) {
        return kind == Appetite.Kind.NEED ? NEED_CAP : WANT_CAP;
    }

    /** Share of the portion taken at a price {@code ratio} times base (1 at base, less when dear). */
    public static double share(Appetite.Kind kind, double ratio) {
        if (!(ratio > 0) || !Double.isFinite(ratio)) return cap(kind);
        return Math.min(cap(kind), Math.pow(ratio, -elasticity(kind)));
    }

    /** Units of a portion taken in a day at price {@code ratio} times base. */
    public static double taken(Appetite.Portion p, double ratio) {
        return p.perDay() * share(p.kind(), ratio);
    }
}
