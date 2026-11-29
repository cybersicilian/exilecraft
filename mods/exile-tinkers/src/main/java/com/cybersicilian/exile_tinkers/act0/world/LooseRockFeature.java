package com.cybersicilian.exile_tinkers.act0.world;

import com.cybersicilian.exile_tinkers.act0.Act0;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Scatters one loose rock at the feature origin (the surface, from the placed feature's heightmap), of the stone that
 * lies under the soil there: granite country has granite rocks, a tuff seam tuff ones. It looks down through the soil
 * for the first stone it knows ({@link Act0#looseRockByStone()}) and falls back to plain stone.
 */
public class LooseRockFeature extends Feature<NoneFeatureConfiguration> {
    /** How far down through the soil it looks for bedrock stone. */
    static final int DEPTH = 16;

    public LooseRockFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos pos = ctx.origin();
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        if (!level.isEmptyBlock(pos) || !ground.isFaceSturdy(level, below, Direction.UP)
                || !(ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(BlockTags.BASE_STONE_OVERWORLD)
                || ground.is(net.minecraft.world.level.block.Blocks.GRAVEL))) {
            return false;
        }
        Map<Block, Block> rocks = Act0.looseRockByStone();
        Block rock = Act0.rock("stone");
        BlockPos.MutableBlockPos probe = below.mutable();
        for (int i = 0; i < DEPTH && probe.getY() > level.getMinBuildHeight(); i++) {
            Block found = rocks.get(level.getBlockState(probe).getBlock());
            if (found != null) {
                rock = found;
                break;
            }
            probe.move(Direction.DOWN);
        }
        level.setBlock(pos, rock.defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }
}
