package com.cybersicilian.exile_legends.heat;

import net.neoforged.neoforge.common.ModConfigSpec;

/** config/exile_legends-heat.toml: one switch for the whole heat system. */
public final class HeatConfig {
    private HeatConfig() {}

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    static final ModConfigSpec.BooleanValue ENABLED = BUILDER
            .comment("Heat that reads the material table: fire and lava ignite, melt and thaw blocks by their",
                    "ignition and melting points (Exile Core's shared table, data/exile_core/exile/block_heat/*.json). false turns it all off.")
            .define("enabled", true);
    static final ModConfigSpec SPEC = BUILDER.build();

    static boolean enabled() {
        return SPEC.isLoaded() && ENABLED.getAsBoolean();
    }
}
