package com.cybersicilian.exile_core.client.motion;

import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/exile_core-motion.toml} (client): each player's own switches for the small animations. */
public final class MotionConfig {
    private static final ModConfigSpec.BooleanValue TILE_BLENDING;
    private static final ModConfigSpec.BooleanValue SWING;
    private static final ModConfigSpec.IntValue SWING_TICKS;
    private static final ModConfigSpec.IntValue SWING_DISTANCE;
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        TILE_BLENDING = b.comment("Blend exposed natural ground edges. Reload chunks with F3+A after changing.")
                .define("tileBlending", true);
        b.push("swing");
        SWING = b.comment("Doors, trapdoors and fence gates swing open and shut instead of snapping.")
                .define("enabled", true);
        SWING_TICKS = b.comment("How long one swing takes, in ticks (20 ticks = 1 second).")
                .defineInRange("ticks", 6, 1, 40);
        SWING_DISTANCE = b.comment("Panels further than this many blocks from the camera snap as in vanilla.")
                .defineInRange("distance", 32, 4, 128);
        b.pop();
        SPEC = b.build();
    }

    private MotionConfig() {}

    public static boolean tileBlending() { return get(TILE_BLENDING); }

    public static boolean swing() { return get(SWING); }

    public static int swingTicks() { return get(SWING_TICKS); }

    public static int swingDistance() { return get(SWING_DISTANCE); }

    private static <T> T get(ModConfigSpec.ConfigValue<T> v) {
        try {
            return v.get();
        } catch (IllegalStateException notLoaded) {
            return v.getDefault();
        }
    }
}
