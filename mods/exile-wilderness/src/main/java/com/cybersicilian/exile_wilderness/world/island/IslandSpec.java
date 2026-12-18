package com.cybersicilian.exile_wilderness.world.island;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.FloatProvider;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * What kind of floating island a structure makes (its JSON, under {@code worldgen/structure}; docs/welkin.md,
 * "Floating islands"). The same mechanism makes the overworld's minor islands and the Welkin's major ones; only these
 * numbers differ.
 *
 * @param radius     the outline's mean radius in blocks
 * @param depth      how far the underside hangs under the centre, as a share of the radius
 * @param level      the y of the island's top, before the ground and the limits move it
 * @param floor      the lowest y the underside may reach (the Welkin keeps islands over its cloud sea)
 * @param ceiling    the highest y the level may take (the overworld keeps islands under the cloud deck)
 * @param clearance  blocks of air at least between the ground below and the underside
 * @param dryLand    skip a spot with water at its centre (an island over the sea would copy the sea floor)
 * @param palette    the blocks when no biome palette matches
 * @param palettes   blocks by the biome of the ground under the centre, first match wins
 * @param lake       a lake set into the top, sometimes
 * @param hut        a building with a chest, sometimes (one of several kinds)
 * @param satellites how many islets float round the island
 * @param bridges    the chance an islet level enough with the island is joined to it by a plank bridge
 * @param biome      a biome painted over the island where the dimension's generator paints (the Welkin's)
 * @param malignance makes the island a source whose ground spreads to the islands near it ({@link Malignance})
 */
public record IslandSpec(IntProvider radius, float depth, IntProvider level, int floor, int ceiling, int clearance,
                         boolean dryLand, Palette palette, List<Palette> palettes, Optional<LakeSpec> lake,
                         Optional<HutSpec> hut, IntProvider satellites, float bridges, Optional<Holder<Biome>> biome,
                         Optional<Malignance.Spec> malignance) {

    public static final MapCodec<IslandSpec> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            IntProvider.codec(2, 64).fieldOf("radius").forGetter(IslandSpec::radius),
            Codec.floatRange(0.2f, 3f).optionalFieldOf("depth", 1f).forGetter(IslandSpec::depth),
            IntProvider.CODEC.fieldOf("level").forGetter(IslandSpec::level),
            Codec.INT.optionalFieldOf("floor", Integer.MIN_VALUE).forGetter(IslandSpec::floor),
            Codec.INT.optionalFieldOf("ceiling", Integer.MAX_VALUE).forGetter(IslandSpec::ceiling),
            Codec.intRange(0, 256).optionalFieldOf("clearance", 16).forGetter(IslandSpec::clearance),
            Codec.BOOL.optionalFieldOf("dry_land", false).forGetter(IslandSpec::dryLand),
            Palette.CODEC.optionalFieldOf("palette", Palette.MEADOW).forGetter(IslandSpec::palette),
            Palette.CODEC.listOf().optionalFieldOf("palettes", List.of()).forGetter(IslandSpec::palettes),
            LakeSpec.CODEC.optionalFieldOf("lake").forGetter(IslandSpec::lake),
            HutSpec.CODEC.optionalFieldOf("hut").forGetter(IslandSpec::hut),
            IntProvider.codec(0, 8).optionalFieldOf("satellites", net.minecraft.util.valueproviders.ConstantInt.ZERO)
                    .forGetter(IslandSpec::satellites),
            Codec.floatRange(0, 1).optionalFieldOf("bridges", 0f).forGetter(IslandSpec::bridges),
            Biome.CODEC.optionalFieldOf("biome").forGetter(IslandSpec::biome),
            Malignance.Spec.CODEC.optionalFieldOf("malignance").forGetter(IslandSpec::malignance)
    ).apply(i, IslandSpec::new));

    /** The palette for ground of this biome: the first whose biomes hold it, else the default. */
    public Palette paletteFor(Holder<Biome> ground) {
        for (Palette p : palettes) {
            if (p.biomes().map(set -> set.contains(ground)).orElse(true)) {
                return p;
            }
        }
        return palette;
    }

    /**
     * An island's blocks: its top, the soil under it, and the rock below, in bands of the strata when it has them
     * (cycled downwards, three blocks a band). An overgrown island grows vines down its rim, hanging roots under its
     * soil and glow berries under its rock. {@code wild} are the plants that stand wild in patches on its top, each
     * patch of one (docs/sky-life.md: ripe sky crops, the stormbloom), placed where they survive.
     */
    public record Palette(Optional<HolderSet<Biome>> biomes, BlockState top, BlockState filler, BlockState body,
                          List<BlockState> strata, boolean overgrown, List<BlockState> wild) {
        public static final Palette MEADOW = new Palette(Optional.empty(), Blocks.GRASS_BLOCK.defaultBlockState(),
                Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState(),
                List.of(Blocks.STONE.defaultBlockState(), Blocks.STONE.defaultBlockState(),
                        Blocks.ANDESITE.defaultBlockState(), Blocks.STONE.defaultBlockState(),
                        Blocks.STONE.defaultBlockState(), Blocks.TUFF.defaultBlockState()), true, List.of());
        public static final Codec<Palette> CODEC = RecordCodecBuilder.create(i -> i.group(
                RegistryCodecs.homogeneousList(Registries.BIOME).optionalFieldOf("biomes").forGetter(Palette::biomes),
                BlockState.CODEC.fieldOf("top").forGetter(Palette::top),
                BlockState.CODEC.fieldOf("filler").forGetter(Palette::filler),
                BlockState.CODEC.fieldOf("body").forGetter(Palette::body),
                BlockState.CODEC.listOf().optionalFieldOf("strata", List.of()).forGetter(Palette::strata),
                Codec.BOOL.optionalFieldOf("overgrown", false).forGetter(Palette::overgrown),
                BlockState.CODEC.listOf().optionalFieldOf("wild", List.of()).forGetter(Palette::wild)
        ).apply(i, Palette::new));

        /** The rock of a stratum: the strata cycled, or the body when there are none. */
        public BlockState rock(int stratum) {
            return strata.isEmpty() ? body : strata.get(Math.floorMod(stratum, strata.size()));
        }
    }

    /**
     * A lake in the top: its chance, size (share of the island's radius), how far off the centre it may sit (share
     * of the radius), depth, whether it spills over the rim as a waterfall, and its bed.
     */
    public record LakeSpec(float chance, FloatProvider size, float offset, IntProvider depth, boolean spill, BlockState bed) {
        public static final Codec<LakeSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0, 1).fieldOf("chance").forGetter(LakeSpec::chance),
                FloatProvider.codec(0.05f, 0.7f).fieldOf("size").forGetter(LakeSpec::size),
                Codec.floatRange(0, 0.6f).optionalFieldOf("offset", 0.2f).forGetter(LakeSpec::offset),
                IntProvider.codec(1, 12).fieldOf("depth").forGetter(LakeSpec::depth),
                Codec.BOOL.optionalFieldOf("spill", true).forGetter(LakeSpec::spill),
                BlockState.CODEC.optionalFieldOf("bed", Blocks.SAND.defaultBlockState()).forGetter(LakeSpec::bed)
        ).apply(i, LakeSpec::new));
    }

    /**
     * A building on the island: its chance, the loot table of its chest, and the kinds it may be with their weights
     * (the lookout aerie when none are listed).
     */
    public record HutSpec(float chance, ResourceKey<LootTable> loot, List<Choice> buildings) {
        public static final Codec<HutSpec> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0, 1).fieldOf("chance").forGetter(HutSpec::chance),
                ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("loot").forGetter(HutSpec::loot),
                Choice.CODEC.listOf().optionalFieldOf("buildings", List.of(new Choice(IslandBuilding.LOOKOUT_AERIE, 1)))
                        .forGetter(HutSpec::buildings)
        ).apply(i, HutSpec::new));

        /** The kinds in the order to try them: one drawn by weight first, then the rest as listed. */
        List<IslandBuilding> order(RandomSource rnd) {
            int total = 0;
            for (Choice c : buildings) {
                total += c.weight();
            }
            int roll = rnd.nextInt(Math.max(1, total));
            List<IslandBuilding> out = new ArrayList<>();
            for (Choice c : buildings) {
                roll -= c.weight();
                if (roll < 0 && out.isEmpty()) {
                    out.add(c.kind());
                }
            }
            for (Choice c : buildings) {
                if (!out.contains(c.kind())) {
                    out.add(c.kind());
                }
            }
            return out;
        }
    }

    /** One kind of building an island may get, and how often. */
    public record Choice(IslandBuilding kind, int weight) {
        public static final Codec<Choice> CODEC = RecordCodecBuilder.create(i -> i.group(
                IslandBuilding.CODEC.fieldOf("kind").forGetter(Choice::kind),
                Codec.intRange(1, 100).optionalFieldOf("weight", 1).forGetter(Choice::weight)
        ).apply(i, Choice::new));
    }
}
