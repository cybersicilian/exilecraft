package com.cybersicilian.exile.rules.multiblock.upgrade;

import java.util.List;

/**
 * The upgrades on one machine, summed and turned into the multipliers a machine applies: {@code workTime} (multiply a
 * job's duration), {@code fuel} (multiply fuel or energy per job), {@code capacity} (multiply storage), {@code jobs}
 * (jobs at once, at least 1) and {@code yield} (chance of an extra output). {@code count} is how many upgrades are on.
 */
public record UpgradeStats(double workTime, double fuel, double capacity, int jobs, double yield, int count) {
    public static final UpgradeStats NONE = new UpgradeStats(1, 1, 1, 1, 0, 0);

    /** Oritech's additive rule: effects sum, then speed and efficiency become reciprocals. */
    public static UpgradeStats of(List<UpgradeEffect> effects) {
        if (effects.isEmpty()) return NONE;
        UpgradeEffect sum = UpgradeEffect.NONE;
        for (UpgradeEffect e : effects) sum = sum.plus(e);
        double fuel = sum.efficiency() >= 0 ? 1 / (1 + sum.efficiency()) : 1 - sum.efficiency();
        return new UpgradeStats(1 / (1 + sum.speed()), fuel, 1 + sum.capacity(), 1 + sum.chambers(), sum.yield(), effects.size());
    }

    /** Draw per tick (stress, energy, smoke) against the machine's own: fuel per job over time per job. */
    public double draw() {
        return fuel / workTime;
    }

    /** A duration in ticks under these upgrades, never below one tick. */
    public int ticks(int base) {
        return Math.max(1, (int) Math.round(base * workTime));
    }

    /** A storage size under these upgrades. */
    public int scaled(int base) {
        return (int) Math.floor(base * capacity);
    }
}
