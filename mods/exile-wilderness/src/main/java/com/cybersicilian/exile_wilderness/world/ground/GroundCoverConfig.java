package com.cybersicilian.exile_wilderness.world.ground;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/**
 * One biome's ground, drawn by {@link GroundCoverFeature} in place of a surface rule, so a biome that has no surface rule
 * of its own (a palette-only biome, #1659) still shows its own ground on whatever slot it shares. Each column whose
 * surface lies in {@code biome} gets, from the top down: {@code layers} (each a block provider and a depth), then
 * {@code strata} (horizontal bands by height down to a depth below the surface, so a cliff shows them in section), all
 * written only over {@code replaceable} ground. {@code dunes} heaps the first layer's block into ridges up to that many
 * blocks high, fading toward the biome's edge; {@code clear} first takes plants and snow off the ground.
 */
public record GroundCoverConfig(ResourceKey<Biome> biome, List<Layer> layers, Optional<Strata> strata, int dunes,
                                boolean clear, TagKey<Block> replaceable) implements FeatureConfiguration {
    /** Natural ground a cover may replace: soil, sand, gravel, clay and the overworld's stones, never a built block. */
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, ExileWilderness.id("ground_cover_replaceable"));
    public static final int MAX_DUNE = 12;

    public static final Codec<GroundCoverConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceKey.codec(Registries.BIOME).fieldOf("biome").forGetter(GroundCoverConfig::biome),
            Layer.CODEC.listOf().optionalFieldOf("layers", List.of()).forGetter(GroundCoverConfig::layers),
            Strata.CODEC.optionalFieldOf("strata").forGetter(GroundCoverConfig::strata),
            Codec.intRange(0, MAX_DUNE).optionalFieldOf("dunes", 0).forGetter(GroundCoverConfig::dunes),
            Codec.BOOL.optionalFieldOf("clear", false).forGetter(GroundCoverConfig::clear),
            TagKey.codec(Registries.BLOCK).optionalFieldOf("replaceable", GROUND).forGetter(GroundCoverConfig::replaceable)
    ).apply(i, GroundCoverConfig::new));

    /** How deep the layers reach in all, at their deepest. */
    int layersDepth() {
        return layers.stream().mapToInt(l -> l.depth().getMaxValue()).sum();
    }

    /** One layer of ground: {@code depth} blocks of {@code state}. */
    public record Layer(BlockStateProvider state, IntProvider depth) {
        public static final Codec<Layer> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockStateProvider.CODEC.fieldOf("state").forGetter(Layer::state),
                IntProvider.codec(0, 16).fieldOf("depth").forGetter(Layer::depth)
        ).apply(i, Layer::new));
    }

    /**
     * Horizontal bands of rock under the layers, down to {@code depth} blocks below the surface; the pattern repeats by
     * absolute height, and {@code dip} lets the bands rise and fall by up to that many blocks over a long distance.
     */
    public record Strata(int depth, List<Band> bands, int dip) {
        public static final Codec<Strata> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 64).fieldOf("depth").forGetter(Strata::depth),
                ExtraCodecs.nonEmptyList(Band.CODEC.listOf()).fieldOf("bands").forGetter(Strata::bands),
                Codec.intRange(0, 8).optionalFieldOf("dip", 0).forGetter(Strata::dip)
        ).apply(i, Strata::new));

        int period() {
            return bands.stream().mapToInt(Band::thickness).sum();
        }

        /** The band at height {@code y} (already shifted by the dip). */
        BlockStateProvider at(int y) {
            int k = Math.floorMod(y, Math.max(1, period()));
            for (Band b : bands) {
                if (k < b.thickness()) {
                    return b.state();
                }
                k -= b.thickness();
            }
            return bands.getLast().state();
        }
    }

    /** One band: {@code thickness} blocks of {@code state}. */
    public record Band(BlockStateProvider state, int thickness) {
        public static final Codec<Band> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockStateProvider.CODEC.fieldOf("state").forGetter(Band::state),
                Codec.intRange(1, 16).fieldOf("thickness").forGetter(Band::thickness)
        ).apply(i, Band::new));
    }
}
