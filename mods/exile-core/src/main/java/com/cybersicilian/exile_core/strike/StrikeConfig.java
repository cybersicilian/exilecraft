package com.cybersicilian.exile_core.strike;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The server's choice for strikes on claimed ground (docs/plans/hbm-port.md § 2.2; Ian 2026-12-07):
 * {@code nukes.claims} = {@code war} (default: claims stand, except between parties at war in the realm simulation),
 * {@code shield} (claims always stand) or {@code off} (nothing is shielded).
 */
public final class StrikeConfig {
    public enum Claims { WAR, SHIELD, OFF }

    static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<Claims> CLAIMS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("nukes");
        CLAIMS = b.comment("Whether a nuke's crater spares claimed ground (homes, outpost deeds, towns, arenas): war lifts the",
                        "shield between parties at war in the realm simulation; shield always spares it; off spares nothing.")
                .defineEnum("claims", Claims.WAR);
        b.pop();
        SPEC = b.build();
    }

    private StrikeConfig() {}

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC, "exile_core-strikes-server.toml");
    }

    public static Claims claims() {
        try {
            return CLAIMS.get();
        } catch (IllegalStateException notLoaded) {
            return Claims.WAR;
        }
    }
}
