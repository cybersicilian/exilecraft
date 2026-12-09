package com.cybersicilian.exile_lens;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

/**
 * The fresh world an autotour runs in: creative, peaceful, cheats on. {@code exile.lens.seed} (-PlensSeed) sets its seed
 * and {@code exile.lens.preset} (-PlensPreset) its world preset by id, {@code minecraft:normal} unless named (so
 * {@code minecraft:flat} or {@code minecraft:amplified} for the worlds a structure must also cope with).
 */
final class LensWorld {
    private LensWorld() {}

    /** A run setting: the environment variable (per queued run) first, then the system property (shared args file). */
    static String setting(String property, String env, String fallback) {
        String fromEnv = System.getenv(env);
        return fromEnv != null && !fromEnv.isBlank() ? fromEnv : System.getProperty(property, fallback);
    }

    static void create(Minecraft mc, String tour) {
        long seed = Long.parseLong(setting("exile.lens.seed", "EXILE_LENS_SEED", "2027"));
        String id = setting("exile.lens.preset", "EXILE_LENS_PRESET", "").trim();
        ResourceKey<WorldPreset> preset = ResourceKey.create(Registries.WORLD_PRESET,
                ResourceLocation.parse(id.isEmpty() ? "minecraft:normal" : id));
        String name = "lens-" + tour + "-" + seed + "-" + System.currentTimeMillis() / 1000;
        ExileLens.LOGGER.info("Exile Lens: creating world {} (seed {}, preset {})", name, seed, preset.location());
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(seed, true, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(preset).value()
                        .createWorldDimensions(), mc.screen);
    }
}
