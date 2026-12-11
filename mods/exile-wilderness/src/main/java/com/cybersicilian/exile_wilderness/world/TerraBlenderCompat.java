package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.datafixers.util.Pair;
import java.util.function.Consumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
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
    /** Cave biomes by depth (#1669): written by tools/gen_cave_biomes.py, placed by the overlay below. */
    static final ResourceKey<Biome> RIME_CAVES = ResourceKey.create(Registries.BIOME, ExileWilderness.id("rime_caves"));
    static final ResourceKey<Biome> SELENITE_CAVES = ResourceKey.create(Registries.BIOME, ExileWilderness.id("selenite_caves"));
    static final ResourceKey<Biome> GUANO_CAVES = ResourceKey.create(Registries.BIOME, ExileWilderness.id("guano_caves"));
    static final ResourceKey<Biome> BRINE_CAVES = ResourceKey.create(Registries.BIOME, ExileWilderness.id("brine_caves"));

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
            // Cave biomes by depth (#1669, docs/biome-expansion.md 3e), each under the surface climate that suits it.
            // Depth 0.2 lies about 25 blocks under the surface; the four keep apart from each other and the hollows.
            cave(overlay, RIME_CAVES, Climate.Parameter.span(-1.0F, -0.45F), Climate.Parameter.span(-1.0F, 1.0F),
                    Climate.Parameter.span(-0.11F, 1.0F), Climate.Parameter.span(0.2F, 0.55F));
            cave(overlay, SELENITE_CAVES, Climate.Parameter.span(0.55F, 1.0F), Climate.Parameter.span(-1.0F, -0.1F),
                    Climate.Parameter.span(-0.11F, 1.0F), Climate.Parameter.span(0.6F, 1.0F));
            cave(overlay, GUANO_CAVES, Climate.Parameter.span(0.55F, 1.0F), Climate.Parameter.span(0.3F, 1.0F),
                    Climate.Parameter.span(-0.11F, 1.0F), Climate.Parameter.span(0.2F, 0.55F));
            cave(overlay, BRINE_CAVES, Climate.Parameter.span(-0.45F, 0.55F), Climate.Parameter.span(-1.0F, 1.0F),
                    Climate.Parameter.span(-0.455F, -0.11F), Climate.Parameter.span(0.25F, 0.55F));
            overlay.build().forEach(mapper);
            registry.getTag(WildBiomes.PALETTE_ONLY).ifPresent(tag -> tag.forEach(biome -> biome.unwrapKey()
                    .ifPresent(key -> mapper.accept(Pair.of(PALETTE_POINT, key)))));
        }

        /** A cave biome's points: its temperature, humidity, continentalness and depth, any erosion and weirdness. */
        private static void cave(VanillaParameterOverlayBuilder overlay, ResourceKey<Biome> biome, Climate.Parameter temperature,
                                 Climate.Parameter humidity, Climate.Parameter continentalness, Climate.Parameter depth) {
            new ParameterUtils.ParameterPointListBuilder()
                    .temperature(temperature)
                    .humidity(humidity)
                    .continentalness(continentalness)
                    .erosion(Climate.Parameter.span(-1.0F, 1.0F))
                    .weirdness(Climate.Parameter.span(-1.0F, 1.0F))
                    .depth(depth)
                    .build().forEach(point -> overlay.add(point, biome));
        }

        /** Past every reachable climate on all six axes, with an offset no real slot pays (PaletteOnly). */
        private static final Climate.ParameterPoint PALETTE_POINT = Climate.parameters(PaletteOnly.FAR,
                PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.OFFSET);
    }
}
