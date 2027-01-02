package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.combat.WieldConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/exile_core-combat.toml}: the numbers of the wield rules (design bible: Combat skills). */
public final class CombatConfig {
    private static final ModConfigSpec.DoubleValue SLOW_PER_LEVEL;
    private static final ModConfigSpec.DoubleValue MAX_SLOW;
    static final ModConfigSpec SPEC;

    static {
        WieldConfig d = WieldConfig.DEFAULTS;
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("wield");
        SLOW_PER_LEVEL = b.comment("Attack speed lost per level a weapon is above your skill in its class (0.025 = 2.5%).")
                .defineInRange("slow_per_level", d.slowPerLevel(), 0.0, 1.0);
        MAX_SLOW = b.comment("The most attack speed a demanding weapon can lose (0.5 = never slower than half speed).")
                .defineInRange("max_slow", d.maxSlow(), 0.0, WieldConfig.LIMIT);
        b.pop();
        SPEC = b.build();
    }

    private CombatConfig() {}

    /** The wield numbers; the defaults until the config file has loaded, so the rules hold from the first tick. */
    public static WieldConfig wield() {
        try {
            return new WieldConfig(SLOW_PER_LEVEL.get(), MAX_SLOW.get());
        } catch (IllegalStateException notLoaded) {
            return WieldConfig.DEFAULTS;
        }
    }
}
