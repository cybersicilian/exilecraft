package com.cybersicilian.exile.rules.combat;

/** A weapon's handling rating only affects the time to recover from a swing. */
public final class WieldRules {
    private WieldRules() {}

    public record Wield(int gap, double attackSpeed) {
        public static final Wield FINE = new Wield(0, 1.0);

        public boolean slowed() { return attackSpeed < 1.0; }

        /** The ADD_MULTIPLIED_TOTAL amount that gives this speed: 0 at full speed, negative when slowed. */
        public double speedModifier() { return attackSpeed - 1.0; }
    }

    public static Wield assess(int handling, int skillLevel, WieldConfig cfg) {
        int gap = Math.max(0, handling - Math.max(0, skillLevel));
        if (gap == 0) return Wield.FINE;
        double slow = Math.min(cfg.maxSlow(), gap * cfg.slowPerLevel());
        return new Wield(gap, 1.0 - slow);
    }
}
