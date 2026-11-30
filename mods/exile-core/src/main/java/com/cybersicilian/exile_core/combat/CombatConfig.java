package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.combat.WieldConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/exile_core-combat.toml}: the numbers of the wield rules (design bible: Combat skills). */
public final class CombatConfig {
    private static final ModConfigSpec.DoubleValue SLOW_PER_LEVEL;
    private static final ModConfigSpec.DoubleValue MAX_SLOW;
    private static final ModConfigSpec.IntValue EFFECTS_GRACE;
    static final ModConfigSpec SPEC;

    static {
        WieldConfig d = WieldConfig.DEFAULTS;
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("wield");
        SLOW_PER_LEVEL = b.comment("Attack speed lost per level a weapon is above your skill in its class (0.025 = 2.5%).")
                .defineInRange("slow_per_level", d.slowPerLevel(), 0.0, 1.0);
        MAX_SLOW = b.comment("The most attack speed an under-skilled weapon can lose (0.5 = never slower than half speed).")
                .defineInRange("max_slow", d.maxSlow(), 0.0, 1.0);
        EFFECTS_GRACE = b.comment("Levels above your skill a weapon may be and still keep its enchantments (0 = none).")
                .defineInRange("effects_grace", d.effectsGrace(), 0, 99);
        b.pop();
        SPEC = b.build();
    }

    private CombatConfig() {}

    /** The wield numbers; the defaults until the config file has loaded, so the rules hold from the first tick. */
    public static WieldConfig wield() {
        try {
            return new WieldConfig(SLOW_PER_LEVEL.get(), MAX_SLOW.get(), EFFECTS_GRACE.get());
        } catch (IllegalStateException notLoaded) {
            return WieldConfig.DEFAULTS;
        }
    }
}
