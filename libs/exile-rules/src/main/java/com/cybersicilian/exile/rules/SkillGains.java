package com.cybersicilian.exile.rules;

/** Applying a fractional stat once, at the action that owns the reward. */
public final class SkillGains {
    private SkillGains() {}

    /** Stochastic rounding for indivisible rewards. Never multiply a stack by repeated rounding. */
    public static int whole(double value, double roll) {
        if (!(value > 0)) return 0;
        if (value >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        int n = (int) value;
        return n + (roll < value - n ? 1 : 0);
    }

    public static int faster(int ticks, double rate) {
        return ticks <= 1 || rate <= 0 ? ticks : Math.max(1, (int) Math.ceil(ticks / (1 + rate)));
    }

    public static long wage(long price, double discount) {
        if (price <= 1 || discount <= 0) return price;
        return Math.max(1, Math.round(price * (1 - discount)));
    }

    /** One completed bar or horn call. Carry the unused fraction into the next performance. */
    public record Phrase(double remaining, int ticks, boolean refrain) {}

    public static Phrase phrase(double stored, double gain, int ticks, double duration) {
        double meter = stored + 1 + gain;
        int length = raised(ticks, ticks * duration, 12000);
        return new Phrase(meter % 5, meter >= 5 ? length * 2 : length, meter >= 5);
    }

    /** Deterministic grades and counts for previews and the matching transaction. */
    public static int raised(int base, double extra, int cap) {
        if (base >= cap || !(extra > 0)) return base;
        return base + (int) Math.min(cap - base, Math.round(extra));
    }
}
