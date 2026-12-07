package com.cybersicilian.exile_commons.economy;

import java.util.Collection;

/**
 * The server's price level: one number every town price and upkeep fee is multiplied by. It follows the quantity
 * of money, P = clamp((M / D)^elasticity, min, max), where M is the coin in circulation (treasuries, Ledger accounts,
 * purses) and D is what the economy can hold without prices rising (townspeople's spending by tier, plus a reserve
 * per active player that grows with character level). P drifts toward that target a share of the gap each day, so
 * inflation is felt over days, not in one jump.
 */
public final class PriceLevel {
    /** Tuning, from the economy data's {@code inflation} block. */
    public record Params(double elasticity, double min, double max, double drift, double holdDays,
                         long playerReserve, double reserveExponent, int activeDays, int reserveSteps, int levelCap) {
        public static final Params DEFAULTS = new Params(0.5, 0.8, 4.0, 0.1, 30, 500, 2.0, 30, 100, 999);

        public Params {
            if (!(elasticity >= 0) || !(min > 0) || !(max >= min) || !(drift >= 0 && drift <= 1) || !(holdDays >= 0)
                    || playerReserve < 0 || !(reserveExponent >= 0) || activeDays < 1 || reserveSteps < 1 || levelCap < 1) {
                throw new IllegalArgumentException("invalid inflation params");
            }
        }
    }

    private PriceLevel() {
    }

    /** Copper a townsperson of a settlement at {@code tier} spends a day, at base prices. */
    public static double dailySpend(Collection<Commodity> goods, Tier tier) {
        double sum = 0;
        for (Commodity c : goods) {
            if (c.minTier().ordinal() <= tier.ordinal()) sum += c.baseValue() * c.dailyUse();
        }
        return sum;
    }

    /**
     * Coin one active player is expected to hold at a character level: reserve x step^exponent, where the step runs
     * from 1 to {@code reserveSteps} as the level runs to {@code levelCap} (#2253). The curve was tuned for a cap of
     * 100; with the cap at 999 a raw level^2 asked about 499 million copper of a top-level player, so the level is
     * scaled onto the tuned range first (level 999 holds 500 x 100^2, 5 million).
     */
    public static double playerReserve(Params p, int characterLevel) {
        double step = Math.min(characterLevel, p.levelCap()) * (double) p.reserveSteps() / p.levelCap();
        return p.playerReserve() * Math.pow(Math.max(1, step), p.reserveExponent());
    }

    /** The level prices settle at for this much money against this much demand. */
    public static double target(Params p, double money, double demand) {
        if (demand <= 0) return 1.0;
        double ratio = Math.max(0, money) / demand;
        double t = ratio <= 0 ? p.min() : Math.pow(ratio, p.elasticity());
        return clamp(p, t);
    }

    /** One day's move: the level closes {@code drift} of the gap to the target, in log terms. */
    public static double step(Params p, double current, double target) {
        double now = current > 0 ? current : 1.0;
        double next = Math.exp(Math.log(now) + p.drift() * (Math.log(target) - Math.log(now)));
        return clamp(p, next);
    }

    /** A base amount at today's level, never below 1 copper for a positive base. */
    public static long apply(long base, double level) {
        if (base <= 0) return base;
        return Math.max(1L, Math.round(base * level));
    }

    private static double clamp(Params p, double v) {
        return Math.max(p.min(), Math.min(p.max(), v));
    }
}
