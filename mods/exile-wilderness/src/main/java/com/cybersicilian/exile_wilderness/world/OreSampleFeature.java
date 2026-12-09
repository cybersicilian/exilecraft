package com.cybersicilian.exile_wilderness.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/**
 * Surface ore samples (#793), the Act 0 rung of the ore-cue ladder (docs/progression/signatures.md): at the origin (the
 * surface, from the placed feature's heightmap) it looks straight down up to {@code reach} blocks for the first block
 * of any listed ore tag ({@code #c:ores/<kind>}, so it reads the ore worldgen placed and keeps no map of its own) and
 * lays that ore's sample on the ground. Nothing found, nothing laid: a sample lies only over a vein. Ore in the top
 * {@link #BARE} blocks is skipped, since it already shows (an outcrop, or a rich deposit's boulder tell, the next
 * rung). Run after the ores (vegetal decoration). {@code datapacks/tools/gen_ores.py} writes the one configuration.
 */
public final class OreSampleFeature extends Feature<OreSampleFeature.Config> {
    /** Ore this near the surface shows for itself: no sample over it. */
    static final int BARE = 2;

    public OreSampleFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos pos = ctx.origin();
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        if (!level.isEmptyBlock(pos) || !ground.isFaceSturdy(level, below, Direction.UP)
                || !(ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(BlockTags.BASE_STONE_OVERWORLD)
                || ground.is(Blocks.GRAVEL))) {
            return false;
        }
        BlockPos.MutableBlockPos probe = below.mutable();
        int floor = level.getMinBuildHeight();
        for (int depth = 0; depth < ctx.config().reach() && probe.getY() > floor; depth++, probe.move(Direction.DOWN)) {
            BlockState here = level.getBlockState(probe);
            for (Sample s : ctx.config().samples()) {
                if (here.is(s.ores())) {
                    if (depth < BARE) return false;
                    level.setBlock(pos, s.sample(), Block.UPDATE_CLIENTS);
                    return true;
                }
            }
        }
        return false;
    }

    /** One ore kind's tag and the sample laid over it. */
    public record Sample(TagKey<Block> ores, BlockState sample) {
        public static final Codec<Sample> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.hashedCodec(Registries.BLOCK).fieldOf("ores").forGetter(Sample::ores),
                BlockState.CODEC.fieldOf("sample").forGetter(Sample::sample)
        ).apply(i, Sample::new));
    }

    /** How deep it looks, and the samples in the order they are tried at each depth. */
    public record Config(int reach, List<Sample> samples) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 64).fieldOf("reach").forGetter(Config::reach),
                Codec.list(Sample.CODEC).fieldOf("samples").forGetter(Config::samples)
        ).apply(i, Config::new));
    }
}
