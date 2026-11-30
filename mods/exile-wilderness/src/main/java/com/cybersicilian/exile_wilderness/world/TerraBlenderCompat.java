package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_wilderness.ExileWilderness;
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

/**
 * Only loaded when TerraBlender is installed. One overworld region where our biomes take vanilla ones' climate slots:
 * the redwood grove for old growth taiga (cool, wet, inland); the Sedgemere for swamp (low, wet ground by water); the
 * Chalk Downs for sunflower plains (open, rolling grassland); the Hazel Coppice for dark forest (temperate woodland).
 * The ring layer then keeps each to its ring (rings/overworld.json).
 */
public final class TerraBlenderCompat {
    private TerraBlenderCompat() {
    }

    public static void registerRegions() {
        Regions.register(new GroveRegion());
    }

    static final class GroveRegion extends Region {
        GroveRegion() {
            super(ExileWilderness.id("overworld"), RegionType.OVERWORLD, 2);
        }

        @Override
        public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mapper) {
            addModifiedVanillaOverworldBiomes(mapper, builder -> {
                builder.replaceBiome(Biomes.OLD_GROWTH_SPRUCE_TAIGA, WildBiomes.REDWOOD_GROVE);
                builder.replaceBiome(Biomes.OLD_GROWTH_PINE_TAIGA, WildBiomes.REDWOOD_GROVE);
                builder.replaceBiome(Biomes.SWAMP, WildBiomes.SEDGEMERE);
                builder.replaceBiome(Biomes.SUNFLOWER_PLAINS, WildBiomes.CHALK_DOWNS);
                builder.replaceBiome(Biomes.DARK_FOREST, WildBiomes.HAZEL_COPPICE);
            });
        }
    }
}
