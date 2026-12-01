package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.mojang.datafixers.util.Pair;
import java.util.function.Consumer;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import terrablender.api.Region;
import terrablender.api.RegionType;
import terrablender.api.Regions;

/** Only loaded when TerraBlender is installed. Places Frontier biomes inside the overworld's climate map. */
public final class TerraBlenderCompat {
    /** Region weight: how often this region is picked against vanilla and other mods' regions. */
    private static final int WEIGHT = 2;

    private TerraBlenderCompat() {
    }

    public static void registerRegions() {
        Regions.register(new FrontierRegion());
    }

    static final class FrontierRegion extends Region {
        FrontierRegion() {
            super(ExileFrontier.id("overworld"), RegionType.OVERWORLD, WEIGHT);
        }

        @Override
        public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mapper) {
            // The Wilds grow where a sparse jungle would: hot, wet and at the jungle's edge.
            // The Scintillant Sands take the desert's slots here; the ring layer keeps them to the Frontier ring.
            addModifiedVanillaOverworldBiomes(mapper, builder -> {
                builder.replaceBiome(Biomes.SPARSE_JUNGLE, FrontierBiomes.VERDIGRIS_WILDS);
                builder.replaceBiome(Biomes.DESERT, FrontierBiomes.SCINTILLANT_SANDS);
            });
        }
    }
}
