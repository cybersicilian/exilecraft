package com.cybersicilian.exile.rules.combat;

/**
 * Gear asks for skill (design bible: Combat skills): what holding a weapon of a given required level costs a player
 * of a given skill level. Pure arithmetic; the game side supplies the levels and applies the result.
 */
public final class WieldRules {
    private WieldRules() {}

    /** What a weapon costs its wielder: levels short, attack speed multiplier (1 = full speed), and whether its special effects are off. */
    public record Wield(int gap, double attackSpeed, boolean effectsOff) {
        public static final Wield FINE = new Wield(0, 1.0, false);

        public boolean underskilled() { return gap > 0; }

        /** The ADD_MULTIPLIED_TOTAL amount that gives this speed: 0 at full speed, negative when slowed. */
        public double speedModifier() { return attackSpeed - 1.0; }
    }

    /** Levels the weapon is above the wielder's skill; 0 when the wielder is up to it. */
    public static int gap(int requiredLevel, int skillLevel) { return Math.max(0, requiredLevel - skillLevel); }

    public static Wield assess(int requiredLevel, int skillLevel, WieldConfig cfg) {
        int gap = gap(requiredLevel, skillLevel);
        if (gap == 0) return Wield.FINE;
        double slow = Math.min(cfg.maxSlow(), gap * cfg.slowPerLevel());
        return new Wield(gap, 1.0 - slow, gap > cfg.effectsGrace());
    }
}
