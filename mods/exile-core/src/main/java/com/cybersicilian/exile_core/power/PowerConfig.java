package com.cybersicilian.exile_core.power;

import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/exile_core-power.toml}: the Block of Redstone as a decaying, mildly radioactive cell. */
public final class PowerConfig {
    private static final ModConfigSpec.DoubleValue HALF_LIFE_DAYS;
    private static final ModConfigSpec.IntValue SICKNESS_RADIUS;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("cells");
        HALF_LIFE_DAYS = b.comment("Half-life of a Block of Redstone's charge, in game days (24,000 ticks). A full cell",
                        "(15) is spent after about 4.8 half-lives. It decays on random ticks, so only in loaded chunks.")
                .defineInRange("half_life_days", 3.0, 0.01, 10_000.0);
        SICKNESS_RADIUS = b.comment("Players within this many blocks of a charged cell get Hunger and Weakness I. 0: off.")
                .defineInRange("sickness_radius", 2, 0, 8);
        b.pop();
        SPEC = b.build();
    }

    private PowerConfig() {}

    public static double halfLifeTicks() {
        return get(HALF_LIFE_DAYS) * 24_000;
    }

    public static int sicknessRadius() {
        try {
            return SICKNESS_RADIUS.get();
        } catch (IllegalStateException notLoaded) {
            return SICKNESS_RADIUS.getDefault();
        }
    }

    private static double get(ModConfigSpec.DoubleValue v) {
        try {
            return v.get();
        } catch (IllegalStateException notLoaded) {
            return v.getDefault();
        }
    }
}
