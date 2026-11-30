package com.cybersicilian.exile_core.killcam.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/exile_core-killcam.toml} (client): each player's own kill cam switches. */
public final class KillCamConfig {
    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.IntValue TICKS;
    private static final ModConfigSpec.IntValue COOLDOWN;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ENABLED = b.comment("Show a short cinematic shot of a particularly spectacular kill.").define("enabled", true);
        TICKS = b.comment("How long one kill cam lasts, in ticks (20 ticks = 1 second). A boss's lasts half again as long.")
                .defineInRange("ticks", 50, 20, 120);
        COOLDOWN = b.comment("At least this many seconds between two kill cams. A boss's last blow ignores it.")
                .defineInRange("cooldownSeconds", 240, 0, 3600);
        SPEC = b.build();
    }

    private KillCamConfig() {}

    public static boolean enabled() { return get(ENABLED); }

    public static int ticks() { return get(TICKS); }

    public static int cooldownTicks() { return get(COOLDOWN) * 20; }

    private static <T> T get(ModConfigSpec.ConfigValue<T> v) {
        try {
            return v.get();
        } catch (IllegalStateException notLoaded) {
            return v.getDefault();
        }
    }
}
