package com.cybersicilian.exile_core.pollution;

import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/exile_core-pollution.toml}: one switch. The numbers live in {@code data/<ns>/exile/pollution/*.json}. */
public final class PollutionConfig {
    private static final ModConfigSpec.BooleanValue ENABLED;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("pollution");
        ENABLED = b.comment("Run the air pollution model and its effects (crop slowdown). Garbage and landfills are unaffected.")
                .define("enabled", true);
        b.pop();
        SPEC = b.build();
    }

    private PollutionConfig() {}

    /** True until the config file has loaded, so the rules hold from the first tick. */
    public static boolean enabled() {
        try {
            return ENABLED.get();
        } catch (IllegalStateException notLoaded) {
            return ENABLED.getDefault();
        }
    }
}
