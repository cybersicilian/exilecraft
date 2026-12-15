package com.cybersicilian.exile_wilderness.world.reef;

import com.cybersicilian.exile_wilderness.block.reef.AnemoneBlock;
import com.cybersicilian.exile_wilderness.block.reef.ReefBlocks;
import com.cybersicilian.exile_wilderness.block.reef.ReefGrowthBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A tide pool (#1782): a rock basin one or two deep in a level shore, holding an urchin or an anemone and a small fish to
 * bucket home to a tank.
 */
public final class TidePoolFeature extends Feature<NoneFeatureConfiguration> {
    public TidePoolFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        BlockPos at = ctx.origin().below();
        int radius = 2 + random.nextInt(2);
        // Level ground all round, or the pool would hang off a slope.
        for (int x = -radius - 1; x <= radius + 1; x++) {
            for (int z = -radius - 1; z <= radius + 1; z++) {
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, at.getX() + x, at.getZ() + z) - 1;
                if (Math.abs(y - at.getY()) > 1 || !level.getFluidState(at.offset(x, 0, z)).isEmpty()) {
                    return false;
                }
            }
        }
        for (int x = -radius - 1; x <= radius + 1; x++) {
            for (int z = -radius - 1; z <= radius + 1; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > radius + 0.9) {
                    continue;
                }
                int depth = d < radius - 1 ? 2 : d < radius ? 1 : 0;
                for (int k = 0; k <= depth; k++) {
                    level.setBlock(at.offset(x, -k, z), k < depth ? Blocks.WATER.defaultBlockState() : rock(random), 2);
                }
                for (int k = 1; k <= 2 && depth > 0; k++) {
                    level.setBlock(at.offset(x, k, z), Blocks.AIR.defaultBlockState(), 2);
                }
                // The rim takes the tide: wet at the flood, and at the ebb something to prise off the rock.
                if (depth == 0 && level.isEmptyBlock(at.offset(x, 1, z))) {
                    level.setBlock(at.offset(x, 1, z), com.cybersicilian.exile_wilderness.block.sea.SeaFarmBlocks.TIDEWATER.get()
                            .defaultBlockState().setValue(com.cybersicilian.exile_wilderness.block.sea.TidewaterBlock.SHELLFISH,
                                    random.nextInt(3) == 0), 2);
                }
            }
        }
        BlockPos bed = at.below();
        ReefGrowthBlock growth = random.nextBoolean() ? ReefBlocks.URCHIN.get() : ReefBlocks.ANEMONE.get();
        level.setBlock(bed, growth.defaultBlockState().setValue(ReefGrowthBlock.WATERLOGGED, true), 2);
        if (growth == ReefBlocks.ANEMONE.get() || random.nextBoolean()) {
            AnemoneBlock.host(level, at);
        }
        return true;
    }

    private static BlockState rock(RandomSource random) {
        return (random.nextInt(3) == 0 ? Blocks.ANDESITE : random.nextInt(6) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE).defaultBlockState();
    }
}
