package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.datafixers.util.Pair;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import terrablender.api.ParameterUtils;
import terrablender.api.Region;
import terrablender.api.RegionType;
import terrablender.api.Regions;
import terrablender.api.VanillaParameterOverlayBuilder;

/**
 * Only loaded when TerraBlender is installed. One overworld region where our biomes take vanilla ones' climate slots:
 * the redwood grove for old growth taiga (cool, wet, inland); the Sedgemere for swamp (low, wet ground by water); the
 * Chalk Downs for sunflower plains (open, rolling grassland); the Hazel Coppice for dark forest (temperate woodland).
 * The ring layer then keeps each to its ring (rings/overworld.json).
 *
 * <p>The Foxfire Hollows are a cave biome of their own, overlaid on the vanilla points: deep (from about y 0 down) under
 * mild, fairly wet inland ground, apart from the lush caves' wettest slot and the dripstone caves' far-inland one.
 * Caves pass through the ring layer, so the hollows can lie under any ring; depth and deepslate are their gate.
 *
 * <p>Every biome in {@code #exile_wilderness:palette_only} is added at a climate point nothing reaches (PaletteOnly): a
 * possible biome that the climate map never returns, placed only by the ring layer's slot sharing (#1654).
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
            VanillaParameterOverlayBuilder overlay = new VanillaParameterOverlayBuilder();
            new ParameterUtils.ParameterPointListBuilder()
                    .temperature(Climate.Parameter.span(-0.15F, 0.55F))
                    .humidity(Climate.Parameter.span(0.3F, 0.7F))
                    .continentalness(Climate.Parameter.span(-0.11F, 0.8F))
                    .erosion(Climate.Parameter.span(-1.0F, 1.0F))
                    .weirdness(Climate.Parameter.span(-1.0F, 1.0F))
                    .depth(Climate.Parameter.span(0.55F, 1.0F))
                    .build().forEach(point -> overlay.add(point, WildBiomes.FOXFIRE_HOLLOWS));
            overlay.build().forEach(pair -> mapper.accept(pair.mapSecond(key -> SWAPS.getOrDefault(key, key))));
            registry.getTag(WildBiomes.PALETTE_ONLY).ifPresent(tag -> tag.forEach(biome -> biome.unwrapKey()
                    .ifPresent(key -> mapper.accept(Pair.of(PALETTE_POINT, key)))));
        }

        /** Past every reachable climate on all six axes, with an offset no real slot pays (PaletteOnly). */
        private static final Climate.ParameterPoint PALETTE_POINT = Climate.parameters(PaletteOnly.FAR,
                PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.OFFSET);

        /** Our surface biomes in vanilla ones' slots. */
        private static final Map<ResourceKey<Biome>, ResourceKey<Biome>> SWAPS = Map.of(
                Biomes.OLD_GROWTH_SPRUCE_TAIGA, WildBiomes.REDWOOD_GROVE,
                Biomes.OLD_GROWTH_PINE_TAIGA, WildBiomes.REDWOOD_GROVE,
                Biomes.SWAMP, WildBiomes.SEDGEMERE,
                Biomes.SUNFLOWER_PLAINS, WildBiomes.CHALK_DOWNS,
                Biomes.DARK_FOREST, WildBiomes.HAZEL_COPPICE);
    }
}
