package com.cybersicilian.exile.rules.combat;

/**
 * Every tunable number of the wield rules (design bible: Combat skills, the bestiary and the map). A weapon above
 * your skill level for its class works but swings slower and misses its special effects.
 *
 * @param slowPerLevel  attack speed lost per level the weapon is above your skill (0.025 = 2.5% a level)
 * @param maxSlow       the most attack speed that can be lost (0.5 = never slower than half speed)
 * @param effectsGrace  levels above your skill that still keep special effects (0 = any gap switches them off)
 */
public record WieldConfig(double slowPerLevel, double maxSlow, int effectsGrace) {
    public static final WieldConfig DEFAULTS = new WieldConfig(0.025, 0.5, 0);

    public WieldConfig {
        slowPerLevel = Math.max(0, slowPerLevel);
        maxSlow = Math.max(0, Math.min(1, maxSlow));
        effectsGrace = Math.max(0, effectsGrace);
    }
}
