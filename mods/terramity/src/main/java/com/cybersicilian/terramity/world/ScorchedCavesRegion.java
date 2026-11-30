package com.cybersicilian.terramity.world;

import com.cybersicilian.terramity.Terramity;
import com.mojang.datafixers.util.Pair;
import java.util.function.Consumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import terrablender.api.Region;
import terrablender.api.RegionType;
import terrablender.api.Regions;

/**
 * Only loaded when TerraBlender is installed. One overworld region: vanilla's own map, plus the Scorched Caves at
 * Terramity's climate point (hot, fairly dry, inland, underground). The biome itself is data
 * (worldgen/biome/scorched_caves.json); its stone is igneostone, laid down by its own features.
 */
public final class ScorchedCavesRegion extends Region {
    public static final ResourceKey<Biome> SCORCHED_CAVES =
            ResourceKey.create(Registries.BIOME, Terramity.id("scorched_caves"));

    private ScorchedCavesRegion() {
        super(Terramity.id("overworld"), RegionType.OVERWORLD, 1);
    }

    public static void register() {
        Regions.register(new ScorchedCavesRegion());
    }

    @Override
    public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mapper) {
        addModifiedVanillaOverworldBiomes(mapper, builder -> {});
        // Terramity 0.9.8's point: temperature, humidity, continentalness, erosion, depth, weirdness.
        addBiome(mapper, Climate.parameters(
                Climate.Parameter.span(0.7F, 1.0F), Climate.Parameter.span(-0.5F, 0.6F),
                Climate.Parameter.span(0.25F, 0.5F), Climate.Parameter.span(-0.3F, 0.3F),
                Climate.Parameter.span(0.2F, 0.9F), Climate.Parameter.span(-0.8F, 1.0F), 0.0F), SCORCHED_CAVES);
    }
}
