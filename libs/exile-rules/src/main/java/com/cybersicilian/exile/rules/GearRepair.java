package com.cybersicilian.exile.rules;

/** Durability policy, independent of item storage and the station implementation. */
public final class GearRepair {
    private GearRepair() {}

    /** Broken repairs lose up to 10% of current capacity, falling to zero at skill 100. */
    public static int repairedMaximum(int maximum, boolean broken, int skillLevel) {
        if (maximum < 1) throw new IllegalArgumentException("maximum must be positive");
        if (!broken) return maximum;
        int level = Math.max(1, Math.min(100, skillLevel));
        long loss = ((long) maximum * (100 - level) + 999) / 1000;
        return Math.max(1, maximum - (int) loss);
    }

    /** A material restores one quarter of capacity, at least one point. */
    public static int repairedDamage(int maximum, int damage) {
        if (maximum < 1 || damage < 0) throw new IllegalArgumentException("invalid durability");
        return Math.max(0, Math.min(maximum, damage) - Math.max(1, maximum / 4));
    }
}
