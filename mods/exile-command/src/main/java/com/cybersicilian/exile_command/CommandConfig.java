package com.cybersicilian.exile_command;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server settings ({@code serverconfig/exile_command-server.toml}). */
public final class CommandConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.IntValue MIN_ELEVATION = B
            .comment("Blocks a command post must stand above the median ground on a ring 16 blocks out")
            .defineInRange("minElevation", 12, 0, 256);
    public static final ModConfigSpec.IntValue SIGHT_RANGE = B
            .comment("How far a post sees: units and move targets beyond this, or behind a wall, can't be ordered")
            .defineInRange("sightRange", 160, 16, 512);
    public static final ModConfigSpec.DoubleValue SOLDIER_RATE = B
            .comment("A squad soldier's daily wage as a share of what their trade would pay them at a station (1 = the same)")
            .defineInRange("soldierRate", 1.0, 0.0, 10.0);
    public static final ModConfigSpec SPEC = B.build();

    private CommandConfig() {
    }

    /** Values with their defaults when the config isn't loaded (unit tests, early calls). */
    public static int minElevation() {
        return SPEC.isLoaded() ? MIN_ELEVATION.get() : MIN_ELEVATION.getDefault();
    }

    public static double soldierRate() {
        return SPEC.isLoaded() ? SOLDIER_RATE.get() : SOLDIER_RATE.getDefault();
    }

    public static int sightRange() {
        return SPEC.isLoaded() ? SIGHT_RANGE.get() : SIGHT_RANGE.getDefault();
    }
}
