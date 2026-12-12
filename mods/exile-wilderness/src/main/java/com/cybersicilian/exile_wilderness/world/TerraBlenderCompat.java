package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.datafixers.util.Pair;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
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
    static final ResourceKey<Biome> LARVIKITE_CAVES = ResourceKey.create(Registries.BIOME, ExileWilderness.id("larvikite_caves"));
    static final ResourceKey<Biome> MARBLE_CAVES = ResourceKey.create(Registries.BIOME, ExileWilderness.id("marble_caves"));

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
            terralith(registry, overlay);
            // Terraria-inspired stone sub-biomes: deep plutonic Larvikite Caverns under cool mountains/uplands, and
            // mid-to-deep classical Marble Galleries under warm-temperate dry hills.
            cave(overlay, LARVIKITE_CAVES, Climate.Parameter.span(-0.45F, 0.05F), Climate.Parameter.span(-1.0F, 0.2F),
                    Climate.Parameter.span(0.03F, 1.0F), Climate.Parameter.span(-1.0F, -0.2225F),
                    Climate.Parameter.span(0.55F, 1.0F));
            cave(overlay, MARBLE_CAVES, Climate.Parameter.span(0.15F, 0.55F), Climate.Parameter.span(-0.5F, 0.3F),
                    Climate.Parameter.span(-0.11F, 0.8F), Climate.Parameter.span(-0.375F, 0.45F),
                    Climate.Parameter.span(0.45F, 0.95F));
            overlay.build().forEach(mapper);
            registry.getTag(WildBiomes.PALETTE_ONLY).ifPresent(tag -> tag.forEach(biome -> biome.unwrapKey()
                    .ifPresent(key -> mapper.accept(Pair.of(PALETTE_POINT, key)))));
        }

        /** A cave biome's points: its temperature, humidity, continentalness and depth, any erosion and weirdness. */
        private static void cave(VanillaParameterOverlayBuilder overlay, ResourceKey<Biome> biome, Climate.Parameter temperature,
                                 Climate.Parameter humidity, Climate.Parameter continentalness, Climate.Parameter depth) {
            cave(overlay, biome, temperature, humidity, continentalness, Climate.Parameter.span(-1.0F, 1.0F), depth);
        }

        private static void cave(VanillaParameterOverlayBuilder overlay, ResourceKey<Biome> biome, Climate.Parameter temperature,
                                 Climate.Parameter humidity, Climate.Parameter continentalness, Climate.Parameter erosion,
                                 Climate.Parameter depth) {
            new ParameterUtils.ParameterPointListBuilder()
                    .temperature(temperature)
                    .humidity(humidity)
                    .continentalness(continentalness)
                    .erosion(erosion)
                    .weirdness(Climate.Parameter.span(-1.0F, 1.0F))
                    .depth(depth)
                    .build().forEach(point -> overlay.add(point, biome));
        }

        /**
         * Terralith's eleven cave biomes under the ground that suits them (#3386, docs/biome-expansion.md 3e), filling the
         * cells the Exile caves and the hollows leave, so each appears in our region instead of almost never. Inland
         * only (the coast's shallow cells are the Brine Caves'). Shallow means depth 0.2 to 0.55 (about y 40 to 0),
         * deep 0.6 to 1 (y 0 to about -50), the mantle under that. Lush caves keep the wettest temperate deep cell and
         * the deep dark its low-erosion bottom. Skipped when Terralith is absent.
         */
        private static void terralith(Registry<Biome> registry, VanillaParameterOverlayBuilder overlay) {
            Climate.Parameter inland = Climate.Parameter.span(-0.11F, 1.0F);
            Climate.Parameter shallow = Climate.Parameter.span(0.2F, 0.55F);
            Climate.Parameter deep = Climate.Parameter.span(0.6F, 1.0F);
            Climate.Parameter cold = Climate.Parameter.span(-1.0F, -0.45F);
            Climate.Parameter mild = Climate.Parameter.span(-0.45F, 0.55F);
            Climate.Parameter hot = Climate.Parameter.span(0.55F, 1.0F);
            Climate.Parameter dry = Climate.Parameter.span(-1.0F, 0.3F);
            Climate.Parameter wet = Climate.Parameter.span(0.3F, 1.0F);
            BiConsumer<String, Climate.Parameter[]> put = (name, p) -> {
                ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME,
                        ResourceLocation.fromNamespaceAndPath("terralith", "cave/" + name));
                if (registry.containsKey(key)) {
                    cave(overlay, key, p[0], p[1], inland, p[2], p[3]);
                }
            };
            Climate.Parameter anyErosion = Climate.Parameter.span(-1.0F, 1.0F);
            // Shallow: under mild, dry ground the rock follows the land (erosion stands in for the country rock: granite
            // under mountains, diorite under hills, andesite under flats); mild, wet ground grows fungi; hot, dry ground tuff.
            put.accept("granite_caves", new Climate.Parameter[] {mild, dry, Climate.Parameter.span(-1.0F, -0.375F), shallow});
            put.accept("diorite_caves", new Climate.Parameter[] {mild, dry, Climate.Parameter.span(-0.375F, 0.05F), shallow});
            put.accept("andesite_caves", new Climate.Parameter[] {mild, dry, Climate.Parameter.span(0.05F, 1.0F), shallow});
            put.accept("fungal_caves", new Climate.Parameter[] {mild, wet, anyErosion, shallow});
            put.accept("tuff_caves", new Climate.Parameter[] {hot, dry, anyErosion, shallow});
            // Deep: frostfire under the cold; thermal and the underground jungle under hot ground, beside the selenite;
            // mild ground's deep caves, and its infested caves under cool, wet ground beside the hollows.
            put.accept("frostfire_caves", new Climate.Parameter[] {cold, Climate.Parameter.span(-1.0F, 1.0F), anyErosion, deep});
            put.accept("thermal_caves", new Climate.Parameter[] {hot, Climate.Parameter.span(-0.1F, 0.3F), anyErosion, deep});
            put.accept("underground_jungle", new Climate.Parameter[] {hot, wet, anyErosion, deep});
            put.accept("deep_caves", new Climate.Parameter[] {mild, dry, anyErosion, deep});
            put.accept("infested_caves", new Climate.Parameter[] {Climate.Parameter.span(-0.45F, -0.15F),
                    Climate.Parameter.span(0.3F, 0.7F), anyErosion, deep});
            // The mantle: under hot ground at the bottom, clear of the deep dark's low erosion.
            put.accept("mantle_caves", new Climate.Parameter[] {hot, Climate.Parameter.span(-1.0F, 1.0F),
                    Climate.Parameter.span(-0.375F, 1.0F), Climate.Parameter.span(1.0F, 1.5F)});
        }

        /** Past every reachable climate on all six axes, with an offset no real slot pays (PaletteOnly). */
        private static final Climate.ParameterPoint PALETTE_POINT = Climate.parameters(PaletteOnly.FAR,
                PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.FAR, PaletteOnly.OFFSET);
    }
}
