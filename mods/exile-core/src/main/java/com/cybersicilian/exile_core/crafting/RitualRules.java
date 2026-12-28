package com.cybersicilian.exile_core.crafting;

import java.util.List;

/** A focus pattern reads from the far edge toward the caster. One item per well is a reusable focus. */
final class RitualRules {
    private RitualRules() {}

    record Power(int seconds, int radius, int resonance, int ticks) {
        Power {
            if (seconds < 1 || seconds > 600 || radius < 0 || radius > 48
                    || resonance < 1 || resonance > 1000 || ticks < 10 || ticks > 400)
                throw new IllegalArgumentException("Invalid ritual power");
        }
    }

    static int drawn(int resonance, int ticks, int elapsed) {
        return Math.min(ticks, Math.max(0, elapsed)) * resonance / ticks;
    }

    record Pattern<T>(List<T> wells, Power base, int extraSeconds, int extraRadius) {
        Pattern {
            wells = List.copyOf(wells);
            if (wells.size() != 6 || extraSeconds < 0 || extraRadius < 0)
                throw new IllegalArgumentException("Expected six foci and non-negative growth");
        }
        boolean matches(List<T> actual) { return wells.equals(actual); }
        Power power(int tier) {
            if (tier < 1 || tier > 3) throw new IllegalArgumentException("Invalid tier");
            return new Power(base.seconds + (tier - 1) * extraSeconds, base.radius + (tier - 1) * extraRadius,
                    base.resonance, base.ticks);
        }
    }

    static boolean corner(int x, int z, int radius) {
        return Math.abs(x) == radius && Math.abs(z) == radius;
    }

    static int tier(int first, int second) {
        return first < 25 ? 1 : second < 49 ? 2 : 3;
    }

    /** Drain in stable corner order. An insufficient balance can never produce a partial debit. */
    static int remaining(int mask, int cost) {
        if (mask < 0 || mask > 15 || cost < 1 || cost > Integer.bitCount(mask)) return -1;
        for (int i=0; i<cost; i++) mask &= mask-1;
        return mask;
    }

    static int firstCup(int mask, boolean filled) {
        for (int n = 0; n < 4; n++) if (((mask & (1 << n)) != 0) == filled) return n;
        return -1;
    }
}
