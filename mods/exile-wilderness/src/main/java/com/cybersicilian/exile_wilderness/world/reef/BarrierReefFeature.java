package com.cybersicilian.exile_wilderness.world.reef;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.reef.AnemoneBlock;
import com.cybersicilian.exile_wilderness.block.reef.ReefBlocks;
import com.cybersicilian.exile_wilderness.block.reef.ReefGrowthBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * The barrier reef (#1782), once a chunk of its biome: a crest of coral two blocks under the surface, a sandy lagoon
 * behind it and the drop-off before it ({@link ReefProfile}), dressed with anemones (and their clownfish), sea fans and
 * urchins. Writes only its own chunk.
 */
public final class BarrierReefFeature extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "barrier_reef"));
    private static final Block[] LIVE = {Blocks.BRAIN_CORAL_BLOCK, Blocks.TUBE_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK,
            Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK};
    private static final Block[] DEAD = {Blocks.DEAD_BRAIN_CORAL_BLOCK, Blocks.DEAD_TUBE_CORAL_BLOCK,
            Blocks.DEAD_BUBBLE_CORAL_BLOCK, Blocks.DEAD_FIRE_CORAL_BLOCK, Blocks.DEAD_HORN_CORAL_BLOCK};
    private static final double SCALE = 150, KIND_SCALE = 11;

    public BarrierReefFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        SimplexNoise noise = new SimplexNoise(new LegacyRandomSource(level.getSeed() ^ 0x5EEF1782L));
        int sea = level.getSeaLevel();
        int x0 = ctx.origin().getX() & ~15, z0 = ctx.origin().getZ() & ~15;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                if (floor >= sea - 1 || !level.getBiome(pos.set(x, floor, z)).is(BIOME)) {
                    continue;
                }
                double n = noise.getValue(x / SCALE, z / SCALE);
                boolean crest = ReefProfile.crest(n);
                int top = ReefProfile.top(n, sea, floor);
                int kind = Math.floorMod((int) Math.floor(noise.getValue(x / KIND_SCALE + 900, z / KIND_SCALE) * 2.5 + 2.5), LIVE.length);
                for (int y = floor; y < top; y++) {
                    level.setBlock(pos.set(x, y, z), crest ? (y == top - 1 ? LIVE : DEAD)[kind].defaultBlockState()
                            : y > top - 4 ? Blocks.SAND.defaultBlockState() : Blocks.SANDSTONE.defaultBlockState(), 2);
                }
                any |= top > floor;
                if (top > floor && crest) {
                    dress(level, pos.set(x, top, z), random);
                }
            }
        }
        return any;
    }

    private static void dress(WorldGenLevel level, BlockPos pos, RandomSource random) {
        float roll = random.nextFloat();
        ReefGrowthBlock block = roll < 0.03f ? ReefBlocks.ANEMONE.get() : roll < 0.09f ? ReefBlocks.SEA_FAN.get()
                : roll < 0.12f ? ReefBlocks.URCHIN.get() : null;
        if (block == null || !level.getBlockState(pos).is(Blocks.WATER)) {
            return;
        }
        BlockState state = block.defaultBlockState().setValue(ReefGrowthBlock.WATERLOGGED, true);
        level.setBlock(pos, state, 2);
        if (block == ReefBlocks.ANEMONE.get() && random.nextInt(3) == 0) {
            AnemoneBlock.host(level, pos);
        }
    }
}
