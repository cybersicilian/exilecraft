package com.cybersicilian.exile_wilderness.world.weather;

import com.cybersicilian.exile_wilderness.mixin.ServerLevelLightningInvoker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Extra natural lightning near players in tagged biomes, including in dry weather (#1712). */
public final class BiomeLightning {
    private static final TagKey<Biome> PRONE = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("exile_wilderness", "lightning_prone"));
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue MEAN_TICKS;
    private static final int RADIUS = 32;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        MEAN_TICKS = builder.comment("Mean ticks between extra strikes per player in a lightning-prone biome; 0 disables.")
                .defineInRange("mean_interval_ticks", 600, 0, 72000);
        SPEC = builder.build();
    }

    private BiomeLightning() {}

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "exile_wilderness-lightning.toml");
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        var level = player.serverLevel();
        int interval = MEAN_TICKS.get();
        // the roll first: the biome lookup is the dearer test and the roll almost always fails (FPS pass, 4 Dec)
        if (interval == 0 || level.random.nextInt(interval) != 0 || !level.getBiome(player.blockPosition()).is(PRONE)) return;
        int x = player.getBlockX() + level.random.nextInt(2 * RADIUS + 1) - RADIUS;
        int z = player.getBlockZ() + level.random.nextInt(2 * RADIUS + 1) - RADIUS;
        BlockPos sample = new BlockPos(x, player.getBlockY(), z);
        if (!level.hasChunkAt(sample) || !level.getBiome(sample).is(PRONE)) return;
        BlockPos target = ((ServerLevelLightningInvoker) level).exileWilderness$lightningTarget(sample);
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(Vec3.atBottomCenterOf(target));
            level.addFreshEntity(bolt);
        }
    }
}
